package io.github.somilkhan.instaeclipse2.mods.feed;
import io.github.somilkhan.instaeclipse2.utils.core.DexKitQueryCache;

import org.luckypray.dexkit.DexKitBridge;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import org.luckypray.dexkit.result.MethodData;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

import io.github.somilkhan.instaeclipse2.compat.XC_MethodHook;
import io.github.somilkhan.instaeclipse2.compat.XposedBridge;
import io.github.somilkhan.instaeclipse2.utils.core.DexKitCache;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker;
import io.github.somilkhan.instaeclipse2.utils.log.ModuleLog;

/**
 * Limits the home feed to accounts the user follows by forcing the feed/timeline request's
 * {@code pagination_source} parameter to {@code "following"}.
 *
 * <p>The feed request builder (IG 452: {@code X.02zt.A01}) is found by its "homecoming_all" +
 * "X-IG-PRIMED-FEED-REQUEST" strings. It fills a generic request builder (a parameter, X.03gG on
 * 452) through {@code (String, String)} adders — some add query/body params, others headers.
 * Every such adder is hooked, but only acts while the feed builder is on the stack
 * (ThreadLocal), so no other API request is touched. If IG skipped the parameter on this code
 * path, it is appended after the builder returns through an adder seen adding a param.
 */
public class FollowingOnlyFeedHook {

    private static final String TAG = "(Eclipse 2 | FollowingFeed): ";
    private static final String KEY = "pagination_source";
    private static final String VALUE = "following";

    private static final String CACHE_BUILD = "FollowingFeed_build";
    private static final String CACHE_ADDERS = "FollowingFeed_adders";

    /**
     * A cached "feed builder not found" is trusted for this long, then discovery re-runs.
     * Mirrors the 24h negative TTL in {@code DexKitCache}: one transient miss (unreadable dex,
     * DexKit hiccup) must not disable the feature for the whole life of the cache.
     */
    static final long MISSING_TTL_MS = 24L * 60 * 60 * 1000;
    private static final String MISSING_PREFIX = "missing@";

    /** Timestamped miss marker written when the feed request builder cannot be found. */
    static String missingMarker(long nowMillis) {
        return MISSING_PREFIX + nowMillis;
    }

    /** True for both the current stamped marker and the legacy unstamped "missing". */
    static boolean isMissingMarker(String value) {
        return value != null && (value.equals("missing") || value.startsWith(MISSING_PREFIX));
    }

    /**
     * Whether a cached miss may still skip discovery. Only a stamped marker inside the TTL
     * counts: the legacy unstamped "missing" written by older builds is treated as expired,
     * so a device already poisoned by one transient miss retries discovery once (and then
     * gets a stamped, expiring marker) instead of staying dead until the cache is wiped.
     */
    static boolean missingStillFresh(String value, long nowMillis) {
        if (value == null || !value.startsWith(MISSING_PREFIX)) return false;
        try {
            long stampedAt = Long.parseLong(value.substring(MISSING_PREFIX.length()));
            return stampedAt > 0 && nowMillis - stampedAt <= MISSING_TTL_MS;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static final java.util.concurrent.atomic.AtomicBoolean RUNTIME_HIT_LOGGED =
            new java.util.concurrent.atomic.AtomicBoolean();

    /**
     * A feed request actually carried {@code pagination_source=following}: record the runtime
     * signal (install-only "Hooked" overstated health when nothing was ever forced), and log
     * the first hit of the process on a normal line — the old probe lines were verbose-gated
     * and invisible in device logs, which is how "suggested posts still shown" stayed opaque.
     */
    static void noteRuntimeHit(String mode) {
        try {
            FeatureStatusTracker.setRuntimeObserved("FollowingOnlyFeed");
        } catch (Throwable ignored) {
            // health bookkeeping must never swallow the runtime line
        }
        if (RUNTIME_HIT_LOGGED.compareAndSet(false, true)) {
            ModuleLog.line(TAG + "✅ pagination_source " + mode + " (following-only feed active)");
        }
    }

    /** Per-call state; non-null only while the feed request builder is running. */
    private static final class CallState {
        boolean paramSeen;
        Method paramAdder;
        Object builder;
        /** How many (String, String) calls landed on the request object during this build. */
        int adderCalls;
        /** Outer builder call when build() nests; restored when this call finishes. */
        CallState prev;
    }

    private static final ThreadLocal<CallState> STATE = new ThreadLocal<>();

    private static final java.util.concurrent.atomic.AtomicBoolean FLAG_OFF_LOGGED =
            new java.util.concurrent.atomic.AtomicBoolean();
    private static final java.util.concurrent.atomic.AtomicBoolean NO_PARAM_LOGGED =
            new java.util.concurrent.atomic.AtomicBoolean();
    private static final java.util.concurrent.atomic.AtomicBoolean BUILDER_ENTERED =
            new java.util.concurrent.atomic.AtomicBoolean();

    private static boolean isParamKey(String key) {
        if (key.isEmpty()) return false;
        for (int i = 0; i < key.length(); i++) {
            char c = key.charAt(i);
            if (!(c == '_' || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9'))) return false;
        }
        return true;
    }

    public void install(DexKitBridge bridge, ClassLoader classLoader) {
        if (!io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags.followingOnlyFeed
                && !DexKitCache.isCacheValid()) return;
        Method build = null;
        List<Method> adders = null;
        if (DexKitCache.isCacheValid()) {
            String cachedBuild = DexKitCache.loadString(CACHE_BUILD);
            if (isMissingMarker(cachedBuild)) {
                if (missingStillFresh(cachedBuild, System.currentTimeMillis())) {
                    ModuleLog.line(TAG + "not available on this version (cached)");
                    return;
                }
                ModuleLog.line(TAG + "cached miss expired; retrying feed request builder discovery");
            }
            build = DexKitCache.loadMethod(CACHE_BUILD, classLoader);
            adders = DexKitCache.loadMethods(CACHE_ADDERS, classLoader);
        }

        if (build == null || adders == null || adders.isEmpty()) {
            build = findBuildMethod(bridge, classLoader);
            if (build == null) {
                DexKitCache.saveString(CACHE_BUILD, missingMarker(System.currentTimeMillis()));
                ModuleLog.line(TAG + "❌ feed request builder not found");
                return;
            }
            adders = findAdders(build);
            if (adders.isEmpty()) {
                ModuleLog.line(TAG + "❌ no param adders on the request builder");
                return;
            }
            DexKitCache.saveMethod(CACHE_BUILD, build);
            DexKitCache.saveMethods(CACHE_ADDERS, adders);
            // Drop any stale miss marker: an expired "missing@…" must not shadow the hit
            // just cached (the read path checks the string marker before the method cache).
            DexKitCache.saveString(CACHE_BUILD, "");
        }
        final int builderArg = builderIndex(build);
        if (builderArg < 0) {
            ModuleLog.line(TAG + "builder parameter not found");
            return;
        }

        XposedBridge.hookMethod(build, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) { io.github.somilkhan.instaeclipse2.utils.core.JitGuard.tick(param.method);
                if (BUILDER_ENTERED.compareAndSet(false, true)) {
                    ModuleLog.line(TAG + "feed request builder entered (followingOnlyFeed="
                            + FeatureFlags.followingOnlyFeed + ")");
                }
                if (!FeatureFlags.followingOnlyFeed) {
                    // The static flag is loaded once at process start; a switch toggled while
                    // Instagram runs stays invisible here. One normal-level line tells the
                    // difference between "hook never fired" and "flag never reached IG".
                    if (FLAG_OFF_LOGGED.compareAndSet(false, true)) {
                        ModuleLog.line(TAG + "feed builder entered but followingOnlyFeed is OFF in this process");
                    }
                    return;
                }
                CallState st = new CallState();
                st.prev = STATE.get();
                st.builder = param.args[builderArg];
                STATE.set(st);
            }

            @Override
            protected void afterHookedMethod(MethodHookParam param) { io.github.somilkhan.instaeclipse2.utils.core.JitGuard.tick(param.method);
                CallState st = STATE.get();
                if (st != null && st.prev != null) STATE.set(st.prev); else STATE.remove();
                if (st == null || st.paramSeen) return;
                if (st.paramAdder == null || st.builder == null) {
                    if (NO_PARAM_LOGGED.compareAndSet(false, true)) {
                        ModuleLog.line(TAG + "feed request finished without " + KEY + ": adderCalls="
                                + st.adderCalls + " paramAdder="
                                + (st.paramAdder == null ? "none" : st.paramAdder.getName()));
                    }
                    return;
                }
                try {
                    st.paramAdder.setAccessible(true);
                    st.paramAdder.invoke(st.builder, KEY, VALUE);
                    noteRuntimeHit("appended");
                } catch (Throwable t) {
                    ModuleLog.line(TAG + "append failed: " + t);
                }
            }
        });

        XC_MethodHook adderHook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) { io.github.somilkhan.instaeclipse2.utils.core.JitGuard.tick(param.method);
                CallState st = STATE.get();
                if (st == null || param.thisObject != st.builder || !(param.args[0] instanceof String)) return;
                st.adderCalls++;
                String key = (String) param.args[0];
                if (KEY.equals(key)) {
                    st.paramSeen = true;
                    param.args[1] = VALUE;
                    noteRuntimeHit("forced");
                } else if (st.paramAdder == null && isParamKey(key)) {
                    // Headers are "X-IG-…"-style; body/query params are lower_snake_case.
                    st.paramAdder = (Method) param.method;
                }
            }
        };
        for (Method m : adders) XposedBridge.hookMethod(m, adderHook);
        FeatureStatusTracker.setHooked("FollowingOnlyFeed");
        ModuleLog.line(TAG + "✅ hooked " + build.getDeclaringClass().getName() + "."
                + build.getName() + " + " + adders.size() + " adders");
    }

    private static Method findBuildMethod(DexKitBridge bridge, ClassLoader classLoader) {
        // IG 458 moved the "homecoming_all" default into a small helper the builder calls, so
        // the builder itself is matched by the header plus the parameter name it writes.
        String[][] fingerprints = {
                {"homecoming_all", "X-IG-PRIMED-FEED-REQUEST"},
                {"pagination_source", "X-IG-PRIMED-FEED-REQUEST"},
        };
        for (String[] strings : fingerprints) {
            try {
                for (MethodData md : DexKitQueryCache.findMethod(bridge, FindMethod.create().matcher(MethodMatcher.create()
                        .usingStrings(strings)))) {
                    if (md.isConstructor() || md.isStaticInitializer()) continue;
                    Method m = md.getMethodInstance(classLoader);
                    if (builderIndex(m) >= 0) return m;
                }
            } catch (Throwable t) {
                ModuleLog.line(TAG + t);
            }
        }
        return null;
    }

    /** Index of the request-builder parameter: the one whose class declares (String, String) adders. */
    private static int builderIndex(Method build) {
        Class<?>[] p = build.getParameterTypes();
        for (int i = 0; i < p.length; i++) {
            if (!p[i].isPrimitive() && !p[i].getName().startsWith("java.")
                    && !p[i].getName().startsWith("android.") && !adders(p[i]).isEmpty()) return i;
        }
        return -1;
    }

    private static List<Method> findAdders(Method build) {
        int idx = builderIndex(build);
        if (idx < 0) return List.of();
        return adders(build.getParameterTypes()[idx]);
    }

    /** Every non-static {@code void (String, String)} method declared on the request builder. */
    private static List<Method> adders(Class<?> builder) {
        List<Method> out = new ArrayList<>();
        for (Method m : builder.getDeclaredMethods()) {
            Class<?>[] p = m.getParameterTypes();
            if (m.getReturnType() == void.class && !Modifier.isStatic(m.getModifiers())
                    && p.length == 2 && p[0] == String.class && p[1] == String.class) {
                out.add(m);
            }
        }
        return out;
    }
}
