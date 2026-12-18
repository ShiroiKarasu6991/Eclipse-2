package io.github.somilkhan.instaeclipse2.mods.ui;
import io.github.somilkhan.instaeclipse2.utils.core.DexKitQueryCache;

import android.view.View;
import android.view.ViewGroup;

import org.luckypray.dexkit.DexKitBridge;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import org.luckypray.dexkit.result.MethodData;

import java.lang.reflect.Constructor;
import java.lang.reflect.Member;

import io.github.somilkhan.instaeclipse2.compat.XC_MethodHook;
import io.github.somilkhan.instaeclipse2.compat.XposedBridge;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker;
import io.github.somilkhan.instaeclipse2.utils.log.ModuleLog;

/**
 * Hide the Notes tray at the top of the DM inbox (#241).
 *
 * The tray is one RecyclerView item whose view holder is built by a constructor using the string
 * "NotesTrayAdapter" (X.0SWg on 452, X.0E97 on 451) with the inflated tray view as a parameter.
 * Collapse that view (GONE + zero size) and keep it collapsed when the list re-lays it out.
 */
public class HideNotesTrayHook {

    private static final String TAG = "(Eclipse 2 | NotesTray): ";

    public void install(DexKitBridge bridge) {
        // IG 451/452: the inbox is Jetpack Compose. The tray is the list-item composable
        // NotesTrayComposeItem.<init>.<anonymous> (X.0D2f.A00(Composer, model, int)V on 452,
        // a generic invoke on 451), found by its compose source-info string (line number left out).
        // Skipping its body renders an empty item; takes effect after an Instagram restart.
        try {
            int n = 0;
            for (MethodData md : DexKitQueryCache.findMethod(bridge, FindMethod.create().matcher(MethodMatcher.create()
                    .usingStrings("NotesTrayComposeItem.<init>.<anonymous> (NotesTrayComposeItem.kt")))) {
                if (md.isConstructor() || md.isStaticInitializer()) continue;
                java.lang.reflect.Method m = md.getMethodInstance(io.github.somilkhan.instaeclipse2.Xposed.Module.hostClassLoader);
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) { io.github.somilkhan.instaeclipse2.utils.core.JitGuard.tick(param.method);
                        if (FeatureFlags.hideNotesTray) param.setResult(null);
                    }
                });
                n++;
                ModuleLog.line(TAG + "✅ compose tray item " + md.getClassName() + "." + md.getName());
            }
            if (n > 0) FeatureStatusTracker.setHooked("HideNotesTray");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "⚠️ compose tray: " + t);
        }
        // IG 457: the inbox tray is the composable lambda that lays out the LazyRow tagged
        // "DirectInboxNotesTray" (X.0BUT.invoke(LazyItemScope, Composer, Int) on 457; it is wrapped by
        // rememberComposableLambda, so returning Unit just leaves that group empty).
        if (installTaggedTray(bridge)) return;
        try {
            Member ctor = null;
            for (MethodData md : DexKitQueryCache.findMethod(bridge, FindMethod.create().matcher(MethodMatcher.create()
                    .usingStrings("NotesTrayAdapter")))) {
                if (!md.isConstructor()) continue;
                Constructor<?> c = md.getConstructorInstance(io.github.somilkhan.instaeclipse2.Xposed.Module.hostClassLoader);
                for (Class<?> p : c.getParameterTypes()) {
                    if (p == View.class) { ctor = c; break; }
                }
                if (ctor != null) break;
            }
            if (ctor == null) {
                ModuleLog.line(TAG + "❌ notes tray holder not found");
                return;
            }
            XposedBridge.hookMethod(ctor, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) { io.github.somilkhan.instaeclipse2.utils.core.JitGuard.tick(param.method);
                    if (!FeatureFlags.hideNotesTray) return;
                    for (Object a : param.args) {
                        if (a instanceof View v && !(a instanceof android.view.LayoutInflater)) {
                            keepCollapsed(v);
                            break;
                        }
                    }
                }
            });
            ModuleLog.line(TAG + "✅ Hooked " + ctor.getDeclaringClass().getName() + ".<init>");
            FeatureStatusTracker.setHooked("HideNotesTray");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "❌ " + t);
        }
    }

    static final String TRAY_TAG = "DirectInboxNotesTray";

    /**
     * The {@code kotlin.Unit.INSTANCE} singleton to return from a skipped tray lambda, or
     * null when it cannot be read. Resolved from the matched method's own return type
     * when that type is {@code kotlin.Unit}, otherwise from the host class loader. Never
     * throws: a missing Unit must not abort the install, and the caller still hooks the
     * tray with a null result (the lambda's result is discarded) instead of skipping it.
     * Fetching Unit before the DexKit query once meant a {@code ClassNotFoundException}
     * stopped the query from ever running on variants without kotlin.Unit on that loader.
     */
    static Object unitInstanceFor(Class<?> returnType) {
        try {
            Class<?> unitClass = returnType != null && "kotlin.Unit".equals(returnType.getName())
                    ? returnType
                    : Class.forName("kotlin.Unit", false,
                            io.github.somilkhan.instaeclipse2.Xposed.Module.hostClassLoader);
            java.lang.reflect.Field instance = unitClass.getField("INSTANCE");
            instance.setAccessible(true);
            return instance.get(null);
        } catch (Throwable t) {
            return null;
        }
    }

    private static boolean installTaggedTray(DexKitBridge bridge) {
        try {
            ClassLoader cl = io.github.somilkhan.instaeclipse2.Xposed.Module.hostClassLoader;
            java.util.List<java.lang.reflect.Method> candidates = new java.util.ArrayList<>();
            for (MethodData md : DexKitQueryCache.findMethod(bridge, FindMethod.create().matcher(MethodMatcher.create()
                    .usingEqStrings(java.util.List.of(TRAY_TAG)).name("invoke")
                    .returnType("java.lang.Object")))) {
                java.lang.reflect.Method m = md.getMethodInstance(cl);
                if (m.getParameterCount() < 2) continue; // composable lambdas get (…, Composer, Int)
                candidates.add(m);
            }
            if (candidates.isEmpty()) return false;
            // Only now that a match exists: fetch Unit lazily. A null Unit must not skip the
            // hook: the composable lambda's result is discarded by the caller, so returning
            // null still leaves the tray's group empty. On a device the field read also
            // initialises kotlin.Unit, so INSTANCE is non-null there.
            Object unit = unitInstanceFor(candidates.get(0).getReturnType());
            if (unit == null) {
                ModuleLog.line(TAG + "ℹ️ tagged tray: kotlin.Unit instance unavailable, returning null");
            }
            int n = 0;
            for (java.lang.reflect.Method m : candidates) {
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) { io.github.somilkhan.instaeclipse2.utils.core.JitGuard.tick(param.method);
                        if (FeatureFlags.hideNotesTray) param.setResult(unit);
                    }
                });
                n++;
                ModuleLog.line(TAG + "✅ tagged tray " + m.getDeclaringClass().getName() + "." + m.getName());
            }
            if (n > 0) FeatureStatusTracker.setHooked("HideNotesTray");
            return n > 0;
        } catch (Throwable t) {
            ModuleLog.line(TAG + "⚠️ tagged tray: " + t);
            return false;
        }
    }

    private static void keepCollapsed(View v) {
        if (v == null) return;
        collapse(v);
        v.addOnLayoutChangeListener((w, l, t, r, b, ol, ot, or, ob) -> {
            if (FeatureFlags.hideNotesTray && (w.getVisibility() != View.GONE || b - t > 0)) w.post(() -> collapse(w));
        });
    }

    private static void collapse(View v) {
        v.setVisibility(View.GONE);
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp != null && (lp.height != 0 || lp.width != 0)) {
            lp.height = 0;
            v.setLayoutParams(lp);
        }
    }
}
