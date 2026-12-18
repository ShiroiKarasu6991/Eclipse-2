package io.github.somilkhan.instaeclipse2.mods.media;

import android.content.ClipDescription;
import android.content.ContentResolver;
import android.net.Uri;
import android.view.inputmethod.InputContentInfo;

import org.luckypray.dexkit.DexKitBridge;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import org.luckypray.dexkit.result.MethodData;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.List;

import io.github.somilkhan.instaeclipse2.compat.AndroidAppHelper;
import io.github.somilkhan.instaeclipse2.compat.XC_MethodHook;
import io.github.somilkhan.instaeclipse2.compat.XposedBridge;
import io.github.somilkhan.instaeclipse2.utils.core.DexKitQueryCache;
import io.github.somilkhan.instaeclipse2.utils.core.JitGuard;
import io.github.somilkhan.instaeclipse2.utils.log.ModuleLog;

/**
 * Sends a GIF picked in the keyboard's GIF picker as an animated image in a DM.
 *
 * <p>Instagram's paste path decodes keyboard content to a bitmap, saves it as a temp JPEG and
 * sends that file as a photo. The hooks keep the original GIF bytes, write them to a cache file,
 * and give the pending media built for that JPEG the GIF file typed as animated media. When any
 * step fails, the JPEG Instagram saved is sent as a still photo.
 *
 * <p>Reference: Piko's {@code KeyboardGif.java} and {@code SendKeyboardGifsPatch.kt}
 * (crimera/piko). This port replaces Piko's smali register edits with Xposed method hooks:
 * the decode task is identified through the composer listener's constructor call, the saved
 * JPEG name through the save call's arguments, and the pending-media fields are changed by
 * reflection.
 *
 * <p>The feature is not wired yet: {@link #featureFlagValue()} is false, so {@link #install}
 * returns before doing anything. See the batch report for the exact wiring steps.
 */
public final class KeyboardGifHook {

    private static final String TAG = "(Eclipse2|KeyboardGif) ";

    static final String MIME_GIF = "image/gif";
    static final String GIF_PREFIX = "direct_temp_photo_";
    static final String GIF_SUFFIX = ".gif";

    /** Instagram rejects larger animated uploads. */
    static final int MAX_GIF_BYTES = 15 * 1024 * 1024;

    /** A send can be dropped before or after Instagram assigns the JPEG name. */
    static final int MAX_GIF_FILES = 8;

    static final String ANIMATED_ENDPOINT = "direct_v2/threads/broadcast/animated_image_attachment/";
    static final String PHOTO_ENDPOINT = "direct_v2/threads/broadcast/photo_attachment/";
    static final String ANIMATED_MEDIA = "ANIMATED_MEDIA";

    private static final ArrayDeque<PendingGif> PENDING = new ArrayDeque<>();

    public KeyboardGifHook() {
    }

    /**
     * Whether the feature is on.
     */
    static boolean featureFlagValue() {
        return io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags.sendKeyboardGifs;
    }

    /** One captured GIF waiting for the bitmap and JPEG name Instagram gives its still copy. */
    static final class PendingGif {
        final File file;
        WeakReference<Object> token;
        String jpegName;

        PendingGif(File file) {
            this.file = file;
        }
    }

    /**
     * Installs the keyboard-GIF hooks. A no-op while {@link #featureFlagValue()} is off.
     */
    public void install(DexKitBridge bridge, ClassLoader classLoader) {
        if (!featureFlagValue()) return;
        try {
            MethodData composer = findComposerListener(bridge);
            if (composer == null) {
                ModuleLog.line(TAG + "❌ composer content listener not found");
                return;
            }
            hookComposer(composer, classLoader);

            MethodData decodeCtor = findDecodeTaskConstructor(composer);
            if (decodeCtor == null) {
                ModuleLog.line(TAG + "⚠️ decode task not found; the GIF stays a still image");
                return;
            }
            Class<?> decodeClass = decodeCtor.getMethodInstance(classLoader).getDeclaringClass();
            Method decodeRun = findRun(decodeClass);
            if (decodeRun == null) {
                ModuleLog.line(TAG + "⚠️ decode task run() not found");
                return;
            }
            hookCapture(decodeRun);

            MethodData sendCtor = findSendRunnableConstructor(bridge, decodeClass, classLoader);
            if (sendCtor == null) {
                ModuleLog.line(TAG + "⚠️ send runnable not found; the GIF stays a still image");
                return;
            }
            Class<?> sendClass = sendCtor.getMethodInstance(classLoader).getDeclaringClass();
            hookBindBitmap(sendCtor, classLoader);

            MethodData sendRun = findRunData(bridge, sendClass);
            if (sendRun == null) {
                ModuleLog.line(TAG + "⚠️ send runnable run() not found");
                return;
            }
            hookSaveName(sendRun, classLoader);
            hookPendingMedia(sendRun, classLoader);
            hookEndpoint(bridge, classLoader);
            ModuleLog.line(TAG + "✅ keyboard GIF hooks installed");
            io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker.setHooked("KeyboardGifs");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "❌ install: " + t);
        }
    }

    // ── Hooks ─────────────────────────────────────────────────────────────────

    private static void hookComposer(MethodData composer, ClassLoader classLoader) throws Exception {
        Method method = composer.getMethodInstance(classLoader);
        XposedBridge.hookMethod(method, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                JitGuard.tick(param.method);
                if (!featureFlagValue()) return;
                if (!Boolean.TRUE.equals(param.getResult())) return;
                if (!isGifContent(param.args)) return;
                // Let the GIF take the image path instead of Instagram's "send GIFs as stickers" toast.
                param.setResult(false);
            }
        });
    }

    private static void hookCapture(Method run) {
        XposedBridge.hookMethod(run, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                JitGuard.tick(param.method);
                if (!featureFlagValue()) return;
                InputContentInfo info = (InputContentInfo) findFieldValue(
                        param.thisObject, InputContentInfo.class, 2);
                if (info != null) capture(info);
            }
        });
    }

    private static void hookBindBitmap(MethodData sendCtor, ClassLoader classLoader) throws Exception {
        Method constructor = sendCtor.getMethodInstance(classLoader);
        XposedBridge.hookMethod(constructor, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                JitGuard.tick(param.method);
                if (!featureFlagValue()) return;
                for (Object arg : param.args) {
                    if (arg instanceof android.graphics.Bitmap) {
                        bind(arg);
                        return;
                    }
                }
            }
        });
    }

    private static void hookSaveName(MethodData sendRun, ClassLoader classLoader) throws Exception {
        MethodData save = null;
        int bitmapIndex = -1;
        int nameIndex = -1;
        for (MethodData invoked : sendRun.getInvokes()) {
            if (!invoked.isMethod()) continue;
            List<String> params = invoked.getParamTypeNames();
            int bitmap = params.indexOf("android.graphics.Bitmap");
            if (bitmap < 0 || params.size() < 7) continue;
            // Bitmap, …, UserSession, Integer, String, String (the saved name), String, int, boolean, boolean
            if (!"java.lang.String".equals(params.get(5))) continue;
            save = invoked;
            bitmapIndex = bitmap;
            nameIndex = 5;
            break;
        }
        if (save == null) {
            ModuleLog.line(TAG + "⚠️ bitmap save call not found; the GIF stays a still image");
            return;
        }
        Method method = save.getMethodInstance(classLoader);
        int bitmapArg = bitmapIndex;
        int nameArg = nameIndex;
        XposedBridge.hookMethod(method, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                JitGuard.tick(param.method);
                if (!featureFlagValue()) return;
                if (param.args.length <= nameArg) return;
                Object bitmap = param.args[bitmapArg];
                Object name = param.args[nameArg];
                if (name instanceof String saved) afterSave(bitmap, saved);
            }
        });
    }

    private static void hookPendingMedia(MethodData sendRun, ClassLoader classLoader)
            throws Exception {
        MethodData builder = null;
        for (MethodData invoked : sendRun.getInvokes()) {
            if (!invoked.isMethod()) continue;
            List<String> params = invoked.getParamTypeNames();
            if (params.size() != 8) continue;
            if (!params.get(0).contains("UserSession")) continue;
            if (!params.get(2).contains("ShareType")) continue;
            if (!"java.lang.String".equals(params.get(5))) continue;
            if (!"java.lang.String".equals(params.get(6))) continue;
            if (!"boolean".equals(params.get(7))) continue;
            builder = invoked;
            break;
        }
        if (builder == null) {
            ModuleLog.line(TAG + "⚠️ pending media builder not found; the GIF stays a still image");
            return;
        }
        Method method = builder.getMethodInstance(classLoader);
        XposedBridge.hookMethod(method, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                JitGuard.tick(param.method);
                if (!featureFlagValue()) return;
                Object pending = param.getResult();
                if (pending == null) return;
                for (Object arg : param.args) {
                    if (!(arg instanceof String path)) continue;
                    String gif = keyboardGifPath(path);
                    if (gif != null) {
                        swapPendingMediaFields(pending, path, gif);
                        return;
                    }
                }
            }
        });
    }

    private static void hookEndpoint(DexKitBridge bridge, ClassLoader classLoader) throws Exception {
        List<MethodData> found = DexKitQueryCache.findMethod(bridge, FindMethod.create()
                .matcher(MethodMatcher.create().usingStrings(ANIMATED_ENDPOINT)));
        if (found == null || found.isEmpty()) {
            ModuleLog.line(TAG + "⚠️ animated endpoint method not found");
            return;
        }
        Method method = found.get(0).getMethodInstance(classLoader);
        XposedBridge.hookMethod(method, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                JitGuard.tick(param.method);
                if (!featureFlagValue()) return;
                if (param.args != null) {
                    for (int i = 0; i < param.args.length; i++) {
                        if (ANIMATED_ENDPOINT.equals(param.args[i])) param.args[i] = PHOTO_ENDPOINT;
                    }
                }
                if (ANIMATED_ENDPOINT.equals(param.getResult())) param.setResult(PHOTO_ENDPOINT);
                replaceStringField(param.getResult(), ANIMATED_ENDPOINT, PHOTO_ENDPOINT);
                replaceStringField(param.thisObject, ANIMATED_ENDPOINT, PHOTO_ENDPOINT);
            }
        });
    }

    // ── Capture and send bookkeeping ─────────────────────────────────────────

    /** Reads the committed GIF on Instagram's background thread, while the URI permission is held. */
    static void capture(InputContentInfo info) {
        File file = null;
        try {
            if (info == null) return;
            ClipDescription description = info.getDescription();
            if (description == null || !description.hasMimeType(MIME_GIF)) return;
            byte[] gif = readGif(info.getContentUri());
            if (gif == null) return;
            android.app.Application app = AndroidAppHelper.currentApplication();
            if (app == null) return;
            file = writeGif(app.getCacheDir(), gif);
            if (file == null) return;
            File evicted = enqueue(file);
            file = null; // the queue now owns the completed file
            if (evicted != null) evicted.delete();
        } catch (Throwable t) {
            ModuleLog.line(TAG + "⚠️ could not prepare the keyboard GIF: " + t);
        } finally {
            if (file != null) file.delete();
        }
    }

    /** Writes verified GIF bytes to a cache file, or null when the data is not a GIF. */
    static File writeGif(File directory, byte[] data) {
        if (directory == null || !isGifData(data)) return null;
        File file = null;
        try {
            file = File.createTempFile(GIF_PREFIX, GIF_SUFFIX, directory);
            try (FileOutputStream out = new FileOutputStream(file)) {
                out.write(data);
            }
            return file;
        } catch (Throwable t) {
            if (file != null) file.delete();
            return null;
        }
    }

    /** Adds a captured file, deleting the oldest when the queue is full. Returns the evicted file. */
    static File enqueue(File file) {
        if (file == null) return null;
        synchronized (PENDING) {
            PENDING.addLast(new PendingGif(file));
            if (PENDING.size() <= MAX_GIF_FILES) return null;
            return PENDING.removeFirst().file;
        }
    }

    /** Ties the oldest unbound GIF to the bitmap Instagram decoded from it. */
    static void bind(Object token) {
        if (token == null) return;
        synchronized (PENDING) {
            for (PendingGif gif : PENDING) {
                if (gif.token == null) {
                    gif.token = new WeakReference<>(token);
                    return;
                }
            }
        }
    }

    /** Records the JPEG name Instagram saved for [token]. */
    static void afterSave(Object token, String name) {
        if (token == null || name == null) return;
        synchronized (PENDING) {
            for (PendingGif gif : PENDING) {
                if (gif.token != null && gif.token.get() == token) {
                    gif.jpegName = name;
                    gif.token.clear();
                    return;
                }
            }
        }
    }

    /**
     * The GIF to upload in place of the photo at [path], once, or null when that photo did not
     * come from a keyboard GIF.
     */
    static String keyboardGifPath(String path) {
        if (path == null) return null;
        String name = new File(path).getName();
        synchronized (PENDING) {
            Iterator<PendingGif> entries = PENDING.iterator();
            while (entries.hasNext()) {
                PendingGif gif = entries.next();
                if (name.equals(gif.jpegName)) {
                    entries.remove();
                    return gif.file.getPath();
                }
            }
        }
        return null;
    }

    static int pendingCount() {
        synchronized (PENDING) {
            return PENDING.size();
        }
    }

    static void resetForTest() {
        synchronized (PENDING) {
            PENDING.clear();
        }
    }

    // ── Pure helpers ─────────────────────────────────────────────────────────

    /** Some keyboards label WebP or PNG stickers as GIFs; only real GIF data goes down this path. */
    static boolean isGifData(byte[] data) {
        return data != null && data.length >= 6
                && data[0] == 'G' && data[1] == 'I' && data[2] == 'F' && data[3] == '8';
    }

    static boolean isGifMime(String mime) {
        return MIME_GIF.equals(mime);
    }

    /** Whether the keyboard content in [args] is a GIF, judged by the InputContentInfo's MIME type. */
    static boolean isGifContent(Object[] args) {
        if (args == null) return false;
        for (Object arg : args) {
            if (arg instanceof InputContentInfo info) {
                ClipDescription description = info.getDescription();
                return description != null && description.hasMimeType(MIME_GIF);
            }
        }
        return false;
    }

    /** Finds the first instance field of [type] in [owner] (or one object below it). */
    static Object findFieldValue(Object owner, Class<?> type, int depth) {
        if (owner == null || type == null || depth < 0) return null;
        for (Class<?> c = owner.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) continue;
                try {
                    field.setAccessible(true);
                    Object value = field.get(owner);
                    if (value == null) continue;
                    if (type.isInstance(value)) return value;
                    if (depth > 0 && mayHoldFields(value.getClass())) {
                        Object nested = findFieldValue(value, type, depth - 1);
                        if (nested != null) return nested;
                    }
                } catch (Throwable ignored) {
                    // an unreadable field must not stop the search
                }
            }
        }
        return null;
    }

    private static boolean mayHoldFields(Class<?> type) {
        if (type.isPrimitive() || type.isEnum() || type.isArray()) return false;
        if (type.getName().startsWith("java.")) return false;
        if (type.getName().startsWith("android.")) return false;
        return true;
    }

    /** Replaces [from] with [to] in a String instance field of [target]. */
    static boolean replaceStringField(Object target, String from, String to) {
        if (target == null || from == null || to == null) return false;
        boolean changed = false;
        for (Class<?> c = target.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || field.getType() != String.class) continue;
                try {
                    field.setAccessible(true);
                    if (from.equals(field.get(target))) {
                        field.set(target, to);
                        changed = true;
                    }
                } catch (Throwable ignored) {
                    // a final or hidden field: try the rest
                }
            }
        }
        return changed;
    }

    /**
     * Gives [pending] the GIF file and animated media type. Returns whether both were changed.
     */
    static boolean swapPendingMediaFields(Object pending, String jpegPath, String gifPath) {
        if (pending == null || jpegPath == null || gifPath == null) return false;
        boolean path = false;
        boolean type = false;
        for (Class<?> c = pending.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) continue;
                try {
                    field.setAccessible(true);
                    Object value = field.get(pending);
                    if (value instanceof String text && text.equals(jpegPath)) {
                        field.set(pending, gifPath);
                        path = true;
                    }
                    Class<?> fieldType = field.getType();
                    if (fieldType.isEnum()) {
                        Object animated = enumConstant(fieldType, ANIMATED_MEDIA);
                        if (animated != null) {
                            field.set(pending, animated);
                            type = true;
                        }
                    }
                } catch (Throwable ignored) {
                    // keep trying the remaining fields
                }
            }
        }
        return path && type;
    }

    static Object enumConstant(Class<?> enumType, String name) {
        if (enumType == null || !enumType.isEnum()) return null;
        for (Object constant : enumType.getEnumConstants()) {
            if (((Enum<?>) constant).name().equals(name)) return constant;
        }
        return null;
    }

    private static byte[] readGif(Uri uri) {
        if (uri == null) return null;
        android.app.Application app = AndroidAppHelper.currentApplication();
        if (app == null) return null;
        ContentResolver resolver = app.getContentResolver();
        try (InputStream in = resolver.openInputStream(uri)) {
            if (in == null) return null;
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
                if (out.size() > MAX_GIF_BYTES) {
                    ModuleLog.line(TAG + "⚠️ GIF larger than " + MAX_GIF_BYTES + " bytes; sending a still image");
                    return null;
                }
            }
            byte[] data = out.toByteArray();
            return isGifData(data) ? data : null;
        } catch (Throwable t) {
            return null;
        }
    }

    // ── DexKit resolution ────────────────────────────────────────────────────

    private static MethodData findComposerListener(DexKitBridge bridge) {
        List<MethodData> found = DexKitQueryCache.findMethod(bridge, FindMethod.create()
                .matcher(MethodMatcher.create()
                        .usingStrings("image/gif", "unsupportedGifError")
                        .returnType("boolean")
                        .paramCount(1)));
        return found == null || found.isEmpty() ? null : found.get(0);
    }

    private static MethodData findDecodeTaskConstructor(MethodData composer) {
        for (MethodData invoked : composer.getInvokes()) {
            if (!invoked.isConstructor()) continue;
            List<String> params = invoked.getParamTypeNames();
            if (!params.contains("com.instagram.common.session.UserSession")) continue;
            if (!params.contains("com.instagram.ui.widget.textview.IgAutoCompleteTextView")) continue;
            return invoked;
        }
        return null;
    }

    private static MethodData findSendRunnableConstructor(DexKitBridge bridge, Class<?> decodeClass,
                                                          ClassLoader classLoader) throws Exception {
        Method run = findRun(decodeClass);
        if (run == null) return null;
        String runDescriptor = run.getDeclaringClass().getName();
        List<MethodData> runs = DexKitQueryCache.findMethod(bridge, FindMethod.create()
                .matcher(MethodMatcher.create().declaredClass(runDescriptor).name("run").paramCount(0)));
        if (runs == null || runs.isEmpty()) return null;
        for (MethodData invoked : runs.get(0).getInvokes()) {
            if (!invoked.isConstructor()) continue;
            if (invoked.getParamTypeNames().contains("android.graphics.Bitmap")) return invoked;
        }
        return null;
    }

    private static MethodData findRunData(DexKitBridge bridge, Class<?> owner) {
        List<MethodData> found = DexKitQueryCache.findMethod(bridge, FindMethod.create()
                .matcher(MethodMatcher.create().declaredClass(owner.getName()).name("run").paramCount(0)));
        return found == null || found.isEmpty() ? null : found.get(0);
    }

    private static Method findRun(Class<?> owner) {
        for (Method method : owner.getDeclaredMethods()) {
            if (!"run".equals(method.getName())) continue;
            if (method.getParameterCount() != 0) continue;
            method.setAccessible(true);
            return method;
        }
        return null;
    }
}
