package io.github.somilkhan.instaeclipse2.mods.misc;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ProgressBar;

import org.luckypray.dexkit.DexKitBridge;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import org.luckypray.dexkit.result.MethodData;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

import io.github.somilkhan.instaeclipse2.compat.XC_MethodHook;
import io.github.somilkhan.instaeclipse2.compat.XposedBridge;
import io.github.somilkhan.instaeclipse2.mods.feed.ZoomableImageView;
import io.github.somilkhan.instaeclipse2.utils.core.DexKitQueryCache;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker;
import io.github.somilkhan.instaeclipse2.utils.log.ModuleLog;

/**
 * Comment photo zoom: a tap on a photo attached to a comment opens it full screen with
 * pinch / drag / double-tap zoom instead of Instagram's fixed, non-zoomable overlay.
 *
 * <p>Ported from HushGram's {@code CommentPhotoZoom} (#932). HushGram injects at the start of the
 * comment photo viewer's open method and returns from it when the extension opened its own
 * viewer. Here the same open method is found at runtime: the comment screen's effect handler
 * ({@code CommentViewUiEffectHandler$handleCommentUiEffects$1}) is the one place that opens a
 * comment's photo, so the callee of that handler taking an Activity first and an ImageUrl among
 * its arguments is the viewer's open method. It is hooked before it runs: with the feature on,
 * the photo's address is read from the ImageUrl, our zoomable viewer opens over the comments and
 * the original overlay is skipped. Everything fails open - flag off, no address or any failure
 * lets Instagram's overlay open exactly as before.
 */
public class CommentPhotoZoomHook {

    /**
     * The comment screen's handler for what its view model asks of the screen, a comment's photo
     * opening among them. Kotlin's name for the coroutine stays in the build (same anchor
     * CommentCopyHook already relies on).
     */
    static final String EFFECT_HANDLER_CLASS =
            "com.instagram.comments.mvvm.view.fragment.CommentViewUiEffectHandler$handleCommentUiEffects$1";

    static final String IMAGE_URL = "com.instagram.common.typedurl.ImageUrl";

    /** Feature id used by the status tracker; the wiring task registers it in the catalog. */
    private static final String FEATURE = "CommentPhotoZoom";

    private static final String TAG = "(Eclipse2|CommentZoom)";

    /** Made on first use: the class also loads in plain-JVM unit tests, where a Handler can't. */
    private static Handler mainHandler() {
        return MainHolder.HANDLER;
    }

    private static final class MainHolder {
        static final Handler HANDLER = new Handler(Looper.getMainLooper());
    }

    /** Index of the ImageUrl argument in the hooked open method; -1 until install resolves it. */
    private static volatile int sImageArg = -1;

    /**
     * The feature switch. The wiring task replaces this with the real
     * {@code FeatureFlags.enableCommentPhotoZoom} read (see the report); false keeps the hook inert
     * until then.
     */
    static boolean featureFlagValue() {
        return false;
    }

    public void install(DexKitBridge bridge, ClassLoader classLoader) {
        try {
            Method open = findPhotoOpen(bridge, classLoader);
            if (open == null) {
                ModuleLog.line(TAG + " ❌ comment photo viewer open method not found");
                if (featureFlagValue()) FeatureStatusTracker.setBroken(FEATURE);
                return;
            }
            sImageArg = imageUrlIndex(open.getParameterTypes(), CommentPhotoZoomHook::isImageUrlType);
            XposedBridge.hookMethod(open, OPEN_HOOK);
            FeatureStatusTracker.setHooked(FEATURE);
            ModuleLog.line(TAG + " ✅ hook installed on " + open.getDeclaringClass().getName()
                    + "." + open.getName() + " (image arg " + sImageArg + ")");
        } catch (Throwable t) {
            ModuleLog.line(TAG + " ❌ install: " + t);
            if (featureFlagValue()) FeatureStatusTracker.setBroken(FEATURE);
        }
    }

    /**
     * The comment photo viewer's open method: the single distinct callee of the effect handler
     * that returns void, takes an Activity first and an ImageUrl among its other arguments.
     * Null when none or several are found - an ambiguous match is never hooked.
     */
    static Method findPhotoOpen(DexKitBridge bridge, ClassLoader classLoader) throws Exception {
        Class<?> handler = classLoader.loadClass(EFFECT_HANDLER_CLASS);
        Method found = null;
        for (Method caller : handler.getDeclaredMethods()) {
            java.util.List<MethodData> callees;
            try {
                callees = DexKitQueryCache.findMethod(bridge, FindMethod.create()
                        .matcher(MethodMatcher.create()
                                .returnType("void")
                                .addCaller(MethodMatcher.create(caller))));
            } catch (Throwable ignored) {
                continue; // a caller DexKit can't match says nothing about the others
            }
            if (callees == null) continue;
            for (MethodData md : callees) {
                Method candidate;
                try {
                    candidate = md.getMethodInstance(classLoader);
                } catch (Throwable ignored) {
                    continue;
                }
                if (!isPhotoOpen(candidate, CommentPhotoZoomHook::isImageUrlType)) continue;
                if (found != null && !sameSignature(found, candidate)) {
                    ModuleLog.line(TAG + " ⚠️ ambiguous photo open: " + found + " / " + candidate);
                    return null;
                }
                found = candidate;
            }
        }
        return found;
    }

    private static boolean sameSignature(Method a, Method b) {
        return a.getName().equals(b.getName())
                && a.getDeclaringClass() == b.getDeclaringClass()
                && java.util.Arrays.equals(a.getParameterTypes(), b.getParameterTypes());
    }

    // ── Pure logic (unit-tested on the JVM) ─────────────────────────────────────

    /** True for the viewer open shape: instance, void, Activity first, an ImageUrl among the rest. */
    static boolean isPhotoOpen(Method method, Predicate<Class<?>> isImageUrl) {
        if (method == null || method.getReturnType() != void.class) return false;
        if (Modifier.isStatic(method.getModifiers())) return false;
        return imageUrlIndex(method.getParameterTypes(), isImageUrl) >= 0;
    }

    /** Index of the ImageUrl argument, or -1 when the parameters aren't (Activity, ..., ImageUrl, ...). */
    static int imageUrlIndex(Class<?>[] params, Predicate<Class<?>> isImageUrl) {
        if (params == null || params.length < 2 || !Activity.class.isAssignableFrom(params[0])) return -1;
        for (int i = 1; i < params.length; i++) {
            if (isImageUrl.test(params[i])) return i;
        }
        return -1;
    }

    /** Whether {@code type} is Instagram's non-obfuscated ImageUrl interface (or an implementation). */
    static boolean isImageUrlType(Class<?> type) {
        if (type == null) return false;
        if (IMAGE_URL.equals(type.getName())) return true;
        try {
            Class<?> base = Class.forName(IMAGE_URL, false, type.getClassLoader());
            return base.isAssignableFrom(type);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** ImageUrl.getUrl() when it is an http(s) address, else null. */
    static String urlOf(Object imageUrl) {
        if (imageUrl == null) return null;
        try {
            Object result = imageUrl.getClass().getMethod("getUrl").invoke(imageUrl);
            if (!(result instanceof String s)) return null;
            return s.startsWith("http") ? s : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** What the hook needs of Instagram and the viewer, so tests can stand in for them. */
    interface Screen {
        /** The address {@code imageUrl} points at, or null. */
        String address(Object imageUrl);

        /** Opens the viewer for {@code address} over {@code activity}. Answers whether it opened. */
        boolean open(Object activity, String address);
    }

    private static final Screen SCREEN = new Screen() {
        @Override
        public String address(Object imageUrl) {
            return urlOf(imageUrl);
        }

        @Override
        public boolean open(Object activity, String address) {
            return activity instanceof Activity && openViewer((Activity) activity, address);
        }
    };

    /**
     * 1 when the photo opened in our viewer, so Instagram's overlay must not open; 0 lets it open
     * as before. Never throws and never opens anything when the feature is off.
     */
    static int opening(Object activity, Object imageUrl) {
        return openingWhen(activity, imageUrl, CommentPhotoZoomHook::featureFlagValue, SCREEN);
    }

    static int openingWhen(Object activity, Object imageUrl, BooleanSupplier on, Screen screen) {
        try {
            if (activity == null || imageUrl == null || on == null || screen == null || !on.getAsBoolean()) return 0;
            String address = screen.address(imageUrl);
            if (address == null || address.isEmpty()) return 0;
            return screen.open(activity, address) ? 1 : 0;
        } catch (Throwable ignored) {
            return 0; // fail open: Instagram's own overlay still opens
        }
    }

    private static final XC_MethodHook OPEN_HOOK = new XC_MethodHook() {
        @Override
        protected void beforeHookedMethod(MethodHookParam param) {
            io.github.somilkhan.instaeclipse2.utils.core.JitGuard.tick(param.method);
            if (!featureFlagValue()) return;
            try {
                int imageArg = sImageArg;
                if (imageArg < 0 || param.args == null || param.args.length <= imageArg) return;
                if (opening(param.args[0], param.args[imageArg]) == 1) {
                    param.setResult(null); // void open method: return at once, overlay never shows
                    FeatureStatusTracker.setRuntimeObserved(FEATURE);
                }
            } catch (Throwable t) {
                ModuleLog.line(TAG + " ❌ open hook: " + t);
            }
        }
    };

    // ── Fullscreen zoom viewer ─────────────────────────────────────────────────

    /** Opens a black fullscreen dialog with the photo and a loading spinner; false if it couldn't. */
    private static boolean openViewer(Activity activity, String address) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return false;
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler().post(() -> openViewer(activity, address));
            return true;
        }
        try {
            Dialog dialog = new Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

            FrameLayout container = new FrameLayout(activity);
            container.setBackgroundColor(Color.BLACK);
            ZoomableImageView zoom = new ZoomableImageView(activity);
            zoom.setOnDismissRequest(dialog::dismiss);
            ProgressBar progress = new ProgressBar(activity);

            container.addView(zoom, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            FrameLayout.LayoutParams progressParams = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
            progressParams.gravity = Gravity.CENTER;
            container.addView(progress, progressParams);

            dialog.setContentView(container);
            Window window = dialog.getWindow();
            if (window != null) {
                window.setBackgroundDrawable(new ColorDrawable(Color.BLACK));
                window.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                        WindowManager.LayoutParams.MATCH_PARENT);
            }
            dialog.setOnDismissListener(d -> zoom.setImageDrawable(null));
            dialog.show();

            new Thread(() -> {
                Bitmap bitmap = fetch(address);
                mainHandler().post(() -> {
                    if (!dialog.isShowing()) return;
                    if (bitmap == null) {
                        dialog.dismiss();
                        return;
                    }
                    progress.setVisibility(ProgressBar.GONE);
                    zoom.setImageBitmap(bitmap);
                });
            }, "Eclipse2-CommentZoom").start();
            return true;
        } catch (Throwable t) {
            ModuleLog.line(TAG + " ❌ overlay: " + t);
            return false;
        }
    }

    /** The photo at {@code address} decoded, or null. Blocking; call off the main thread. */
    private static Bitmap fetch(String address) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(address).openConnection();
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(10_000);
            conn.setReadTimeout(20_000);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)");
            if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) return null;
            try (InputStream in = conn.getInputStream()) {
                return BitmapFactory.decodeStream(in);
            }
        } catch (Throwable t) {
            ModuleLog.line(TAG + " ❌ fetch: " + t);
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }
}
