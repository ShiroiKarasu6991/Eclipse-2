package io.github.somilkhan.instaeclipse2.mods.ghost;
import io.github.somilkhan.instaeclipse2.utils.core.DexKitQueryCache;

import org.luckypray.dexkit.DexKitBridge;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import org.luckypray.dexkit.result.MethodData;

import java.lang.reflect.Method;
import java.util.List;

import io.github.somilkhan.instaeclipse2.compat.XC_MethodHook;
import io.github.somilkhan.instaeclipse2.compat.XposedBridge;
import io.github.somilkhan.instaeclipse2.utils.core.DexKitCache;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker;
import io.github.somilkhan.instaeclipse2.utils.log.ModuleLog;

/**
 * Makes view-once and view-twice (replayable) media behave like permanent media.
 *
 * Instagram parses the server's JSON "view_mode" field in the visual-message
 * unsafeParseFromJson parser and stores it as a plain String on the media model.
 *
 * Possible values:
 *   "once"       — view once (disappears after one open)
 *   "replayable" — view twice (one extra replay allowed)
 *   "permanent"  — normal media, always accessible
 *
 * We hook the parser method after it runs and replace any non-permanent
 * view_mode value with "permanent" so Instagram renders the media normally.
 *
 * DexKit fingerprint: the JSON parser is the (1-parameter) method using
 * "raven_media", "visual_media" AND "expiring_media_client_seen_count". The companion
 * serializer in the same class has 2 parameters, so the parameter count keeps them
 * apart; the voice parser uses "voice_media", so "raven_media" selects the visual one.
 * Do NOT anchor on "view_mode" or "archived_media_timestamp" alone: DexKit matches
 * strings by substring, and other methods (a static field-name lookup in X.0000 on
 * IG 457, a nested media parser) contain those strings, so the real DM parser was
 * never hooked. Verified unique on IG 457, 458 and 459 (hook-verify).
 */
public class GhostPermanentViewHook {

    public static final String PERMANENT = "permanent";
    private static final java.util.Set<Class<?>> LOGGED_UNRESOLVED =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    public void install(DexKitBridge bridge, ClassLoader classLoader) {
        if (DexKitCache.isCacheValid()) {
            Method cached = DexKitCache.loadMethod("ViewOnceMediaParser", classLoader);
            if (cached != null) {
                XposedBridge.hookMethod(cached, buildHook());
                FeatureStatusTracker.setHooked("PermanentViewMode");
                return;
            }
        }

        try {
            List<MethodData> methods = DexKitQueryCache.findMethod(bridge, FindMethod.create()
                    .matcher(MethodMatcher.create()
                            .usingStrings("raven_media", "visual_media",
                                    "expiring_media_client_seen_count")
                            .paramCount(1)));

            if (methods.isEmpty()) {
                ModuleLog.line("(Eclipse2|ViewOnceMedia) ❌ unsafeParseFromJson not found");
                return;
            }

            // Pick the method whose return type is not void (the parser returns the model object;
            // the serializer returns void). Fall back to the first candidate if none match.
            Method target = null;
            for (MethodData md : methods) {
                try {
                    Method m = md.getMethodInstance(classLoader);
                    if (m.getReturnType() != void.class) {
                        target = m;
                        break;
                    }
                } catch (Throwable ignored) {}
            }
            if (target == null) {
                // Fallback: just use the first found
                try {
                    target = methods.get(0).getMethodInstance(classLoader);
                } catch (Throwable t) {
                    ModuleLog.line("(Eclipse2|ViewOnceMedia) ❌ Could not resolve method: " + t);
                    return;
                }
            }

            ModuleLog.line("(Eclipse2|ViewOnceMedia) ✅ hooking "
                    + target.getDeclaringClass().getName() + "." + target.getName());

            DexKitCache.saveMethod("ViewOnceMediaParser", target);
            XposedBridge.hookMethod(target, buildHook());

            FeatureStatusTracker.setHooked("PermanentViewMode");
            ModuleLog.line("(Eclipse2|ViewOnceMedia) ✅ hooked");

        } catch (Throwable t) {
            ModuleLog.line("(Eclipse2|ViewOnceMedia) ❌ " + t);
        }
    }

    private static XC_MethodHook buildHook() {
        return new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) { io.github.somilkhan.instaeclipse2.utils.core.JitGuard.tick(param.method);
                if (!FeatureFlags.permanentViewMode) return;
                Object result = param.getResult();
                if (result == null) return;

                // seen_count gates the conversion so we don't "un-consume" media whose CDN URL is
                // already gone. Its field is resolved once per class (instance ints only; named
                // or unique, see PermanentViewModel); if it can't be resolved the gate is skipped.
                Class<?> cls = result.getClass();
                PermanentViewModel.SeenCount sc = PermanentViewModel.resolveSeenCount(cls);
                if (sc.field == null && LOGGED_UNRESOLVED.add(cls)) {
                    ModuleLog.line("(Eclipse2|ViewOnceMedia) seen_count unresolved on " + cls.getName()
                            + " (" + sc.unresolvedReason + "); converting without the seen gate");
                }
                int seenCount = PermanentViewModel.readSeenCount(result, sc);

                // Decide before mutating anything: original once/twice type, then the seen gate.
                String original = PermanentViewModel.originalMode(result);
                if (original == null) return;
                if (PermanentViewModel.consumed(original, seenCount)) {
                    ModuleLog.line("(Eclipse2|ViewOnceMedia) mode=" + original + " seen=" + seenCount
                            + " already consumed; not converting");
                    return;
                }

                // Rewrite every view_mode field to "permanent" (both once and replayable) so IG
                // shows the media as re-viewable instead of consuming it on open.
                int rewritten = PermanentViewModel.rewriteViewModes(result, PERMANENT);
                if (rewritten > 0) {
                    ModuleLog.line("(Eclipse2|ViewOnceMedia) mode=" + original + " seen=" + seenCount
                            + " -> permanent (" + rewritten + " field(s))");
                }
            }
        };
    }
}
