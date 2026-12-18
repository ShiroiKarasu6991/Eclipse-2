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
import io.github.somilkhan.instaeclipse2.Xposed.Module;
import io.github.somilkhan.instaeclipse2.utils.core.DexKitCache;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker;
import io.github.somilkhan.instaeclipse2.utils.log.ModuleLog;

public class GhostViewOnceHook {

    private static final java.util.Set<String> LOGGED_FIRED =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    public void handleViewOnceBlock(DexKitBridge bridge) {
        if (DexKitCache.isCacheValid()) {
            List<Method> cached = DexKitCache.loadMethods("GhostViewOnce", Module.hostClassLoader);
            if (cached != null && !cached.isEmpty()) {
                for (Method m : cached) XposedBridge.hookMethod(m, buildViewOnceHook());
                ModuleLog.line("(Eclipse 2 | ViewOnce): ✅ Hooked (cached): " + cached.size() + " method(s)");
                FeatureStatusTracker.setHooked("GhostViewOnce");
                return;
            }
        }

        List<Method> resolved = new java.util.ArrayList<>();

        // Primary anchor (IG 447+): the visual view-once "item seen" reporter was inlined
        // into the handler. It contains BOTH the stable REST path and the visual media type
        // "raven_media". The voice sibling uses the SAME path but "voice_media", so ANDing
        // "raven_media" selects only the view-once (visual) reporter — never voice.
        boolean hooked = tryHookViewOnce(bridge,
                FindMethod.create().matcher(MethodMatcher.create()
                        .usingStrings("direct_v2/visual_threads/%s/item_seen/", "raven_media")),
                "endpoint+raven_media", resolved);

        // IG 457+ also reports the opened visual item through the per-item mutation
        // "direct_v2/visual_threads/%s/visual_items/%s/seen/". Blocking only the
        // item_seen reporter above still let the server consume the view-once media,
        // so the opened photo became inactive and could not be saved.
        hooked |= tryHookViewOnce(bridge,
                FindMethod.create().matcher(MethodMatcher.create()
                        .usingStrings("direct_v2/visual_threads/%s/visual_items/%s/seen/")),
                "visual_items/seen", resolved);

        // Legacy fallback (IG 436 and older): the reporter inlined the marker name
        // "visual_item_seen" rather than the REST path. Same (3-param, void) shape.
        if (!hooked) {
            hooked = tryHookViewOnce(bridge,
                    FindMethod.create().matcher(MethodMatcher.create()
                            .usingStrings("visual_item_seen")),
                    "visual_item_seen", resolved);
        }

        if (!resolved.isEmpty()) DexKitCache.saveMethods("GhostViewOnce", resolved);
        if (!hooked) {
            ModuleLog.line("(Eclipse 2 | ViewOnce): ❌ No view-once seen-reporter method found");
        }
    }

    /**
     * Finds a (3-param, void) method matching the query and hooks it. Both anchors resolve
     * to a visual-only "report seen" handler, so unconditional setResult(null) is safe.
     */
    private boolean tryHookViewOnce(DexKitBridge bridge, FindMethod query, String tag, List<Method> resolved) {
        try {
            List<MethodData> methods = DexKitQueryCache.findMethod(bridge, query);
            if (methods.isEmpty()) {
                // Normal-level, not a failure marker: some anchors are build-dependent (the
                // per-item visual_items mutation does not exist as a literal on IG 458/459;
                // the item_seen reporter above covers the same server effect).
                ModuleLog.line("(Eclipse 2 | ViewOnce): ℹ️ no method for " + tag);
                return false;
            }
            for (MethodData method : methods) {
                if (method.getParamTypes().size() != 3) continue;
                if (!String.valueOf(method.getReturnType()).contains("void")) continue;

                Method reflectMethod;
                try {
                    reflectMethod = method.getMethodInstance(Module.hostClassLoader);
                } catch (Throwable e) {
                    continue;
                }

                resolved.add(reflectMethod);
                XposedBridge.hookMethod(reflectMethod, buildViewOnceHook());
                ModuleLog.line("(Eclipse 2 | ViewOnce): ✅ Hooked (" + tag + "): "
                        + method.getClassName() + "." + method.getName());
                FeatureStatusTracker.setHooked("GhostViewOnce");
                return true;
            }
        } catch (Throwable e) {
            ModuleLog.line("(Eclipse 2 | ViewOnce): ❌ Exception (" + tag + "): " + e.getMessage());
        }
        return false;
    }

    private static XC_MethodHook buildViewOnceHook() {
        return new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) { io.github.somilkhan.instaeclipse2.utils.core.JitGuard.tick(param.method);
                // The hooked methods are visual/view-once seen-reporters only (selected via
                // "raven_media" on 447 / the visual_items mutation / hardcoded "visual_item_seen"
                // on 436). Skipping them suppresses just the view-once "seen/opened" report;
                // voice/other sends are different methods and are untouched.
                // Permanent View needs the same block: without it the server consumes the media
                // even though the model was rewritten to "permanent".
                if (!FeatureFlags.isGhostViewOnce && !FeatureFlags.permanentViewMode) return;
                String key = param.method.getDeclaringClass().getName() + "." + param.method.getName();
                if (LOGGED_FIRED.add(key)) {
                    ModuleLog.line("(Eclipse 2 | ViewOnce): 🛡️ suppressed seen report " + key
                            + " (hide=" + FeatureFlags.isGhostViewOnce
                            + " permanent=" + FeatureFlags.permanentViewMode + ")");
                }
                param.setResult(null);
            }
        };
    }
}
