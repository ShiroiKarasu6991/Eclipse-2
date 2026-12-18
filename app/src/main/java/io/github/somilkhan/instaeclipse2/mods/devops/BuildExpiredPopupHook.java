package io.github.somilkhan.instaeclipse2.mods.devops;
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

public class BuildExpiredPopupHook {

    private static final String CACHE_SHOW  = "BuildExpiredShow";
    private static final String CACHE_CHECK = "BuildExpiredCheck";

    public void install(DexKitBridge bridge, ClassLoader classLoader) {

        // No-op the method that shows the popup — blocks all three internal paths:
        //   1. lockout_active pref = true  → shows immediately
        //   2. snooze expired              → shows via snooze dialog
        //   3. age threshold exceeded      → shows force-update dialog
        XC_MethodHook noOpHook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) { io.github.somilkhan.instaeclipse2.utils.core.JitGuard.tick(param.method);
                if (FeatureFlags.removeBuildExpiredPopup) {
                    param.setResult(null); // void return → method becomes no-op
                }
            }
        };

        // Secondary defence: hook the snooze-expired boolean check.
        // Returns false so even if the show method is not found, the snooze
        // check keeps reporting "not expired".
        XC_MethodHook falseHook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) { io.github.somilkhan.instaeclipse2.utils.core.JitGuard.tick(param.method);
                if (FeatureFlags.removeBuildExpiredPopup) {
                    param.setResult(false);
                }
            }
        };

        boolean hookedMain = false;

        // ── Cache path ────────────────────────────────────────────────────────
        if (DexKitCache.isCacheValid()) {
            Method show = DexKitCache.loadMethod(CACHE_SHOW, classLoader);
            if (show != null) {
                XposedBridge.hookMethod(show, noOpHook);
                FeatureStatusTracker.setHooked("RemoveBuildExpiredPopup");
                hookedMain = true;
            }
            Method check = DexKitCache.loadMethod(CACHE_CHECK, classLoader);
            if (check != null) {
                XposedBridge.hookMethod(check, falseHook);
            }
            if (hookedMain) return;
        }

        // ── DexKit path ───────────────────────────────────────────────────────
        try {
            // Primary: find the show-popup method. Older builds read "lockout_active" inside
            // the show method itself. IG 459 moved that string to a small setter on the same
            // class (A04(Z)V) while the show method (A03(FragmentActivity, ...)V) kept its
            // shape, so match the string first and then the shape on its owner class.
            List<MethodData> lockoutMethods = DexKitQueryCache.findMethod(bridge, FindMethod.create()
                    .matcher(MethodMatcher.create()
                            .usingStrings("lockout_active")));

            java.util.LinkedHashSet<String> lockoutOwners = new java.util.LinkedHashSet<>();
            for (MethodData md : lockoutMethods) {
                lockoutOwners.add(md.getClassName());
                if (!hookedMain) hookedMain = hookShowPopup(md, classLoader, noOpHook);
            }

            for (String owner : lockoutOwners) {
                if (hookedMain) break;
                List<MethodData> candidates = DexKitQueryCache.findMethod(bridge, FindMethod.create()
                        .matcher(MethodMatcher.create()
                                .declaredClass(owner)
                                .returnType("void")));
                for (MethodData md : candidates) {
                    if (hookShowPopup(md, classLoader, noOpHook)) {
                        hookedMain = true;
                        break;
                    }
                }
            }

            if (!hookedMain) {
                ModuleLog.line("(Eclipse2|BuildExpired) ⚠️ show-popup method not found, falling back to boolean hook only");
            }

            // Secondary: hook the snooze-expired boolean check
            List<MethodData> checkMethods = DexKitQueryCache.findMethod(bridge, FindMethod.create()
                    .matcher(MethodMatcher.create()
                            .usingStrings("snooze_expiration_lockout_manager")
                            .returnType("boolean")));

            for (MethodData md : checkMethods) {
                Method method;
                try { method = md.getMethodInstance(classLoader); } catch (Throwable e) { continue; }

                XposedBridge.hookMethod(method, falseHook);
                DexKitCache.saveMethod(CACHE_CHECK, method);
                ModuleLog.line("(Eclipse2|BuildExpired) ✅ hooked snooze-check → "
                        + md.getClassName() + "." + md.getName());
                if (!hookedMain) {
                    FeatureStatusTracker.setHooked("RemoveBuildExpiredPopup");
                }
                break;
            }

        } catch (Throwable t) {
            ModuleLog.line("(Eclipse2|BuildExpired) ❌ install: " + t);
        }
    }

    /** Hooks a candidate if it is the popup show method: void, first arg FragmentActivity. */
    private boolean hookShowPopup(MethodData md, ClassLoader classLoader, XC_MethodHook noOpHook) {
        Method method;
        try { method = md.getMethodInstance(classLoader); } catch (Throwable e) { return false; }
        if (method.getReturnType() != void.class) return false;

        Class<?>[] params = method.getParameterTypes();
        if (params.length < 1) return false;
        // Must take FragmentActivity as first arg; skip boolean-only variants
        if (!params[0].getName().contains("FragmentActivity")) return false;

        XposedBridge.hookMethod(method, noOpHook);
        DexKitCache.saveMethod(CACHE_SHOW, method);
        ModuleLog.line("(Eclipse2|BuildExpired) ✅ hooked show-popup → "
                + md.getClassName() + "." + md.getName());
        FeatureStatusTracker.setHooked("RemoveBuildExpiredPopup");
        return true;
    }
}
