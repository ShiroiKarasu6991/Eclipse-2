package io.github.somilkhan.instaeclipse2.mods.media;

import android.os.Build;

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
import io.github.somilkhan.instaeclipse2.utils.core.DexKitQueryCache;
import io.github.somilkhan.instaeclipse2.utils.core.JitGuard;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker;
import io.github.somilkhan.instaeclipse2.utils.log.ModuleLog;

/**
 * Keeps HDR on photo uploads: an Ultra HDR JPEG carries a gain map beside the picture, and
 * Instagram only keeps it on Android 14+ when its own Ultra HDR check answers yes.
 *
 * <p>The check is the one static {@code (UserSession)Z} method that
 * {@code ThumbnailPreviewFragment.onResume()} calls before putting the preview window in HDR
 * color mode. It reads the Android version and returns once; with the switch on we hook its
 * return and answer yes on Android 14+, so Instagram's own gain-map render and JPEG save path
 * does the rest. Instagram's checks that the photo is an Ultra HDR JPEG at all still decide, so
 * an ordinary photo or a phone older than Android 14 goes up as before.
 *
 * <p>The final renderer ({@code ImageFinalRenderer}) draws the edited photo and its gain map.
 * Its color gain map flag is the one boolean-returning app method it calls that takes a single
 * app object; hooked only while the renderer runs, it is raised the same way.
 *
 * <p>Everything fails open: switch off, settings not read yet, Instagram's answer already yes,
 * or anything thrown leaves Instagram's own answer in place.
 */
public class HdrUploadsHook {

    private static final String TAG = "(Eclipse 2 | HdrUploads): ";

    /** Public IG entry point whose onResume calls the Ultra HDR check. */
    private static final String THUMBNAIL_PREVIEW =
            "instagram.features.creation.fragment.preview.ThumbnailPreviewFragment";
    private static final String USER_SESSION = "com.instagram.common.session.UserSession";

    /** Loaded by the final renderer that draws the edited photo and its gain map and saves them. */
    private static final String FINAL_RENDERER_MARKER = "ImageFinalRenderer";
    private static final String SET_GAINMAP =
            "Landroid/graphics/Bitmap;->setGainmap(Landroid/graphics/Gainmap;)V";

    /** Android 14, the first with gain maps in Bitmap and its JPEG encoder. */
    static final int GAINMAP_SDK = 34;

    /** True only while the final renderer runs, so the color flag hook cannot leak outside it. */
    static final ThreadLocal<Boolean> IN_RENDERER = new ThreadLocal<>();

    /**
     * The feature switch. The feature-connect task wires this to the FeatureFlags field; it is
     * false until then, so every hook below answers exactly what Instagram answered.
     */
    static boolean featureFlagValue() {
        return false;
    }

    /**
     * Instagram's Ultra HDR answer (non-zero is yes), raised to yes when the phone can keep a gain
     * map and the switch is on. Never lowers an answer Instagram already gave.
     */
    static int ultraHdrAnswer(int instagram, int sdkInt, boolean switchOn) {
        if (instagram != 0 || sdkInt < GAINMAP_SDK || !switchOn) return instagram;
        return 1;
    }

    /** The renderer's flag for gain maps in color: the same rule as {@link #ultraHdrAnswer}. */
    static int colorGainmapAnswer(int instagram, int sdkInt, boolean switchOn) {
        return ultraHdrAnswer(instagram, sdkInt, switchOn);
    }

    /** A library type, whose boolean checks are never the gain map flag. */
    static boolean isFrameworkType(String name) {
        if (name == null) return true;
        String n = name.replace('/', '.');
        return n.startsWith("android.") || n.startsWith("androidx.")
                || n.startsWith("java.") || n.startsWith("javax.")
                || n.startsWith("kotlin.") || n.startsWith("com.facebook.")
                || n.startsWith("com.google.") || n.startsWith("dalvik.");
    }

    public void install(DexKitBridge bridge, ClassLoader classLoader) {
        int hooked = installUltraHdrGate(bridge, classLoader)
                + installColorGainmapFlag(bridge, classLoader);
        if (hooked > 0) {
            FeatureStatusTracker.setHooked("HdrUploads");
            ModuleLog.line(TAG + "✅ " + hooked + " HDR upload hook(s) installed");
        } else {
            ModuleLog.line(TAG + "❌ no HDR upload hook resolved");
            if (featureFlagValue()) FeatureStatusTracker.setBroken("HdrUploads");
        }
    }

    // ── Ultra HDR gate (photo preview) ─────────────────────────────────────────

    private static int installUltraHdrGate(DexKitBridge bridge, ClassLoader cl) {
        try {
            List<Method> gates = DexKitCache.methods("HdrUploads.ultraHdrGate", cl, () -> {
                List<Method> found = new ArrayList<>();
                for (MethodData onResume : DexKitQueryCache.findMethod(bridge, FindMethod.create()
                        .matcher(MethodMatcher.create()
                                .declaredClass(THUMBNAIL_PREVIEW)
                                .name("onResume")
                                .paramCount(0)
                                .returnType("void")))) {
                    Method gate = firstStaticInvoke(onResume, cl, HdrUploadsHook::isUltraHdrGate);
                    if (gate != null) {
                        found.add(gate);
                        break;
                    }
                }
                return found;
            });
            int n = 0;
            for (Method gate : gates) {
                XposedBridge.hookMethod(gate, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        JitGuard.tick(param.method);
                        if (param.hasThrowable()) return;
                        Object result = param.getResult();
                        if (!(result instanceof Integer)) return;
                        param.setResult(ultraHdrAnswer((Integer) result,
                                Build.VERSION.SDK_INT, featureFlagValue()));
                    }
                });
                n++;
            }
            ModuleLog.line(TAG + (n > 0 ? "✅ Ultra HDR gate hooked" : "⚠️ Ultra HDR gate not found"));
            return n;
        } catch (Throwable t) {
            ModuleLog.line(TAG + "❌ Ultra HDR gate – " + t);
            return 0;
        }
    }

    /** The static {@code (UserSession)Z} check called from the preview's onResume. */
    static boolean isUltraHdrGate(Method m) {
        Class<?>[] p = m.getParameterTypes();
        return Modifier.isStatic(m.getModifiers())
                && m.getReturnType() == boolean.class
                && p.length == 1 && p[0].getName().equals(USER_SESSION);
    }

    // ── Color gain map flag (final renderer) ──────────────────────────────────

    private static int installColorGainmapFlag(DexKitBridge bridge, ClassLoader cl) {
        try {
            // Pair: {renderer, color flag}. One cached entry keeps both resolved together.
            List<Method> pair = DexKitCache.methods("HdrUploads.colorGainmap", cl, () -> {
                List<Method> found = new ArrayList<>();
                for (MethodData renderer : DexKitQueryCache.findMethod(bridge, FindMethod.create()
                        .matcher(MethodMatcher.create()
                                .addUsingString(FINAL_RENDERER_MARKER)
                                .addInvoke(SET_GAINMAP)))) {
                    Method flag = uniqueColorFlag(renderer, cl);
                    if (flag == null) continue;
                    try {
                        found.add(renderer.getMethodInstance(cl));
                        found.add(flag);
                    } catch (Throwable ignored) {
                        found.clear();
                    }
                    break;
                }
                return found;
            });
            if (pair.size() < 2) {
                ModuleLog.line(TAG + "⚠️ color gain map flag not found");
                return 0;
            }
            XposedBridge.hookMethod(pair.get(0), new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    IN_RENDERER.set(Boolean.TRUE);
                }

                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    IN_RENDERER.remove();
                }
            });
            XposedBridge.hookMethod(pair.get(1), new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    JitGuard.tick(param.method);
                    if (IN_RENDERER.get() == null || param.hasThrowable()) return;
                    Object result = param.getResult();
                    if (!(result instanceof Boolean)) return;
                    param.setResult(colorGainmapAnswer(((Boolean) result) ? 1 : 0,
                            Build.VERSION.SDK_INT, featureFlagValue()) != 0);
                }
            });
            ModuleLog.line(TAG + "✅ color gain map flag hooked");
            return 1;
        } catch (Throwable t) {
            ModuleLog.line(TAG + "⚠️ color gain map – " + t);
            return 0;
        }
    }

    /**
     * The one boolean app method the renderer calls that takes a single app object, or null when
     * there is none or more than one. Library checks (iterators, collections, handlers) are skipped.
     */
    static Method uniqueColorFlag(MethodData renderer, ClassLoader cl) {
        Method found = null;
        for (MethodData invoked : renderer.getInvokes()) {
            if (!"boolean".equals(invoked.getReturnTypeName())) continue;
            List<String> params = invoked.getParamTypeNames();
            if (params.size() != 1 || isFrameworkType(params.get(0))) continue;
            if (isFrameworkType(invoked.getDeclaredClassName())) continue;
            Method m;
            try {
                m = invoked.getMethodInstance(cl);
            } catch (Throwable ignored) {
                continue;
            }
            if (found != null && !found.equals(m)) return null;
            found = m;
        }
        return found;
    }

    // ── DexKit helpers ─────────────────────────────────────────────────────────

    /** First method invoked by {@code owner} that is static and satisfies {@code test}. */
    static Method firstStaticInvoke(MethodData owner, ClassLoader cl,
                                    java.util.function.Predicate<Method> test) {
        for (MethodData invoked : owner.getInvokes()) {
            if (!invoked.isMethod()) continue;
            try {
                Method m = invoked.getMethodInstance(cl);
                if (Modifier.isStatic(m.getModifiers()) && test.test(m)) return m;
            } catch (Throwable ignored) {
                // unresolvable framework/synthetic reference
            }
        }
        return null;
    }
}
