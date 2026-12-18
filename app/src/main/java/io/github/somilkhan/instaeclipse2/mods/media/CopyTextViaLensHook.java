package io.github.somilkhan.instaeclipse2.mods.media;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.PixelCopy;
import android.view.View;
import android.view.Window;

import org.luckypray.dexkit.DexKitBridge;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import org.luckypray.dexkit.result.MethodData;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import io.github.somilkhan.instaeclipse2.compat.AndroidAppHelper;
import io.github.somilkhan.instaeclipse2.compat.XC_MethodHook;
import io.github.somilkhan.instaeclipse2.compat.XposedBridge;
import io.github.somilkhan.instaeclipse2.compat.XposedHelpers;
import io.github.somilkhan.instaeclipse2.utils.core.DexKitQueryCache;
import io.github.somilkhan.instaeclipse2.utils.core.JitGuard;
import io.github.somilkhan.instaeclipse2.utils.i18n.I18n;
import io.github.somilkhan.instaeclipse2.utils.log.ModuleLog;

/**
 * Copies what the screen shows through Google Lens, for text Instagram draws but doesn't let you
 * select (story/reel overlays, stickers, captions over video).
 *
 * <p>Modelled on HushGram's {@code TextGrab} (download/TextGrab.java): the window is read with
 * {@link PixelCopy}, written as a JPEG into Instagram's own cache, and offered through
 * Instagram's {@code androidx.core.content.FileProvider} to Lens. Lens does the reading, so no
 * text-extraction hook is needed and nothing depends on obfuscated text models.
 *
 * <p>The row joins the story overflow menu next to Download. The menu builders and tap
 * dispatchers are the ones {@link StoryDownloadHook} already resolves from the stable
 * "[INTERNAL] Pause Playback" anchor, reused here without touching that class.
 *
 * <p>The feature is not wired yet: {@link #featureFlagValue()} is false, so {@link #install}
 * returns before doing anything. See the batch report for the exact wiring steps.
 */
public final class CopyTextViaLensHook {

    private static final String TAG = "(Eclipse2|Lens) ";

    /** Menu row label; the English fallback when no activity is around to translate it. */
    static final String ROW_LABEL = "Copy text with Lens";

    /** The row label in the user's language. */
    static String rowLabel() {
        Activity activity = currentActivity;
        return activity == null ? ROW_LABEL
                : I18n.t(activity, io.github.somilkhan.instaeclipse2.R.string.ig_copy_text_lens);
    }

    /** The Google app, whose share target for a picture is Google Lens. */
    static final String LENS_PACKAGE = "com.google.android.googlequicksearchbox";
    /** Its Lens share target, named so Android doesn't ask between Lens and the Google app's Save. */
    static final String LENS_ENTRY = "com.google.android.apps.search.lens.LensShareEntryPointActivity";
    /** Instagram's FileProvider, found by class since a second install renames its authority. */
    static final String FILE_PROVIDER = "androidx.core.content.FileProvider";
    /** The root Instagram's provider gives its cache folder, and the folder under it these go in. */
    static final String CACHE_ROOT = "cache";
    static final String CACHE_FOLDER = "eclipse2-text";
    static final String MIME_TYPE = "image/jpeg";
    /** JPEG quality: text stays sharp and the file stays small. */
    static final int JPEG_QUALITY = 92;
    /** How long the menu gets to close before the screen is read, so the menu isn't in the picture. */
    static final long MENU_CLOSE_DELAY_MS = 400;

    private static volatile Activity currentActivity;
    private static volatile Handler mainHandler;

    public CopyTextViaLensHook() {
    }

    /**
     * Whether the feature is on.
     */
    static boolean featureFlagValue() {
        return io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags.copyTextViaLens;
    }

    /**
     * Installs the menu row and its tap handler. A no-op while {@link #featureFlagValue()} is off.
     */
    public void install(DexKitBridge bridge, ClassLoader classLoader) {
        if (!featureFlagValue()) return;
        try {
            trackActivity();
            List<MethodData> anchors = DexKitQueryCache.findMethod(bridge, FindMethod.create()
                    .matcher(MethodMatcher.create().usingStrings("[INTERNAL] Pause Playback")));
            if (anchors == null || anchors.isEmpty()) {
                ModuleLog.line(TAG + "❌ story menu anchor not found");
                return;
            }
            int rows = hookRows(anchors, classLoader);
            int clicks = hookClicks(bridge, classLoader);
            if (rows > 0 && clicks > 0) {
                io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker.setHooked("CopyTextViaLens");
            }
            ModuleLog.line(TAG + "✅ row hooked on " + rows + " builder(s), tap on " + clicks + " dispatcher(s)");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "❌ install: " + t);
        }
    }

    /** Keeps the resumed activity, so a tap can read the window it happened in. */
    private static void trackActivity() {
        XC_MethodHook tracker = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                JitGuard.tick(param.method);
                currentActivity = (Activity) param.thisObject;
            }
        };
        XposedHelpers.findAndHookMethod(Activity.class, "onResume", tracker);
        XposedHelpers.findAndHookMethod(Activity.class, "onDestroy", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                JitGuard.tick(param.method);
                if (currentActivity == param.thisObject) currentActivity = null;
            }
        });
    }

    /** Appends the row to every CharSequence[] story-menu builder. */
    private static int hookRows(List<MethodData> anchors, ClassLoader classLoader) {
        XC_MethodHook row = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                JitGuard.tick(param.method);
                if (param.hasThrowable() || !(param.getResult() instanceof CharSequence[] original)) return;
                CharSequence[] extended = appendRow(original, rowLabel());
                if (extended != original) param.setResult(extended);
            }
        };
        int hooked = 0;
        for (Method builder : StoryDownloadHook.storyOptionBuilders(anchors, classLoader)) {
            try {
                XposedBridge.hookMethod(builder, row);
                hooked++;
            } catch (Throwable ignored) {
            }
        }
        return hooked;
    }

    /** Handles a tap on the row: closes the menu first, then reads the screen. */
    private static int hookClicks(DexKitBridge bridge, ClassLoader classLoader) {
        XC_MethodHook click = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                JitGuard.tick(param.method);
                if (!isTappedRow(param.args, rowLabel())) return;
                param.setResult(null); // void dispatcher: the row is ours, Instagram has nothing to do
                Activity activity = currentActivity;
                main().postDelayed(() -> grab(activity), MENU_CLOSE_DELAY_MS);
            }
        };
        int hooked = 0;
        for (Method dispatcher : StoryDownloadHook.storyClickDispatchers(bridge, classLoader)) {
            try {
                XposedBridge.hookMethod(dispatcher, click);
                hooked++;
            } catch (Throwable ignored) {
            }
        }
        return hooked;
    }

    private static Handler main() {
        Handler handler = mainHandler;
        if (handler == null) {
            handler = new Handler(Looper.getMainLooper());
            mainHandler = handler;
        }
        return handler;
    }

    /**
     * Reads [activity]'s window and sends it to Lens. Main thread; never throws into Instagram.
     */
    static void grab(Activity activity) {
        try {
            if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
                ModuleLog.line(TAG + "⚠️ no open activity to read");
                return;
            }
            Window window = activity.getWindow();
            View decor = window == null ? null : window.peekDecorView();
            if (decor == null || decor.getWidth() <= 0 || decor.getHeight() <= 0) {
                ModuleLog.line(TAG + "⚠️ nothing on screen to read");
                return;
            }
            Bitmap picture = Bitmap.createBitmap(decor.getWidth(), decor.getHeight(), Bitmap.Config.ARGB_8888);
            PixelCopy.request(window, picture, result -> {
                if (result != PixelCopy.SUCCESS) {
                    picture.recycle();
                    ModuleLog.line(TAG + "⚠️ the screen wouldn't copy, result=" + result);
                    return;
                }
                writeThenShare(activity, picture);
            }, main());
        } catch (Throwable t) {
            ModuleLog.line(TAG + "❌ grab: " + t);
        }
    }

    /** Writes the picture off the main thread, then sends it from the main thread. */
    private static void writeThenShare(Activity activity, Bitmap picture) {
        Context app = activity.getApplicationContext();
        try {
            Thread writer = new Thread(() -> {
                File file = write(app, picture);
                main().post(() -> {
                    if (file == null) ModuleLog.line(TAG + "⚠️ the picture wouldn't write");
                    else share(activity, file);
                });
            }, "Eclipse 2 copy text");
            writer.setDaemon(true);
            writer.start();
        } catch (RuntimeException | OutOfMemoryError unstarted) {
            picture.recycle();
            ModuleLog.line(TAG + "❌ writer: " + unstarted);
        }
    }

    /**
     * [picture] as a JPEG in the cache folder, older ones deleted first, or null when it won't
     * write. Recycles the picture.
     */
    static File write(Context context, Bitmap picture) {
        try {
            File folder = new File(context.getCacheDir(), CACHE_FOLDER);
            if (!folder.mkdirs() && !folder.isDirectory()) return null;
            prune(folder);
            File file = new File(folder, fileName(System.currentTimeMillis()));
            try (OutputStream out = new FileOutputStream(file)) {
                return picture.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out) ? file : null;
            }
        } catch (Throwable t) {
            ModuleLog.line(TAG + "⚠️ write: " + t);
            return null;
        } finally {
            picture.recycle();
        }
    }

    /**
     * Deletes every file in [folder], so only the picture written next is kept. Answers how many
     * were deleted; a missing folder deletes nothing.
     */
    static int prune(File folder) {
        if (folder == null || !folder.isDirectory()) return 0;
        File[] files = folder.listFiles();
        if (files == null) return 0;
        int deleted = 0;
        for (File file : files) {
            if (file.isFile() && file.delete()) deleted++;
        }
        return deleted;
    }

    /**
     * Offers [file] to Lens, or to the share sheet when Lens isn't there.
     */
    static void share(Activity activity, File file) {
        try {
            String authority = fileProviderAuthority(activity);
            if (authority == null) {
                ModuleLog.line(TAG + "⚠️ Instagram's FileProvider authority not found");
                return;
            }
            Uri uri = Uri.parse(cacheUri(authority, file.getName()));
            Intent share = new Intent(Intent.ACTION_SEND).setType(MIME_TYPE)
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            share.setClipData(ClipData.newRawUri("", uri));
            try {
                activity.startActivity(new Intent(share).setClassName(LENS_PACKAGE, LENS_ENTRY));
                ModuleLog.line(TAG + "✅ sent to Lens");
                return;
            } catch (ActivityNotFoundException noEntry) {
                // A Google app that moved its Lens target still takes the picture by package.
            }
            try {
                activity.startActivity(new Intent(share).setPackage(LENS_PACKAGE));
                ModuleLog.line(TAG + "✅ sent to the Google app");
                return;
            } catch (ActivityNotFoundException noLens) {
                // Fall through to whatever reads pictures.
            }
            Intent chooser = Intent.createChooser(share, I18n.t(activity, io.github.somilkhan.instaeclipse2.R.string.ig_copy_text_lens))
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            activity.startActivity(chooser);
            ModuleLog.line(TAG + "✅ sent to the share sheet");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "❌ share: " + t);
        }
    }

    /** The authority of Instagram's FileProvider, which shares its cache folder, or null. */
    static String fileProviderAuthority(Context context) {
        try {
            PackageInfo info = context.getPackageManager()
                    .getPackageInfo(context.getPackageName(), PackageManager.GET_PROVIDERS);
            List<Provider> providers = new ArrayList<>();
            if (info.providers != null) {
                for (ProviderInfo provider : info.providers) {
                    providers.add(new Provider(provider.name, provider.authority));
                }
            }
            return pickAuthority(providers);
        } catch (PackageManager.NameNotFoundException | RuntimeException unreadable) {
            ModuleLog.line(TAG + "⚠️ providers unreadable: " + unreadable);
            return null;
        }
    }

    /** A provider as the package manager declares it. */
    static final class Provider {
        final String name;
        final String authority;

        Provider(String name, String authority) {
            this.name = name;
            this.authority = authority;
        }
    }

    /**
     * The first authority declared by [FILE_PROVIDER], without the ";user" suffix a work profile
     * adds, or null when there is none.
     */
    static String pickAuthority(List<Provider> providers) {
        if (providers == null) return null;
        for (Provider provider : providers) {
            if (provider == null || !FILE_PROVIDER.equals(provider.name) || provider.authority == null) continue;
            String authority = provider.authority.split(";")[0].trim();
            if (!authority.isEmpty()) return authority;
        }
        return null;
    }

    /** The content URI the FileProvider serves [fileName] under. */
    static String cacheUri(String authority, String fileName) {
        return "content://" + authority + "/" + CACHE_ROOT + "/" + CACHE_FOLDER + "/" + fileName;
    }

    /** The cache file name for a picture read at [timeMillis]. */
    static String fileName(long timeMillis) {
        return "screen-" + timeMillis + ".jpg";
    }

    /**
     * [original] with [label] at the end, or [original] itself when it already holds the label or
     * the label is blank. The original array is never changed.
     */
    static CharSequence[] appendRow(CharSequence[] original, String label) {
        if (original == null || label == null || label.trim().isEmpty()) return original;
        for (CharSequence row : original) {
            if (row != null && label.contentEquals(row)) return original;
        }
        CharSequence[] extended = new CharSequence[original.length + 1];
        System.arraycopy(original, 0, extended, 0, original.length);
        extended[original.length] = label;
        return extended;
    }

    /** Whether one of [args] is the tapped row [label], however the menu styled it. */
    static boolean isTappedRow(Object[] args, String label) {
        if (args == null || label == null) return false;
        for (Object arg : args) {
            if (arg instanceof CharSequence && label.contentEquals((CharSequence) arg)) return true;
        }
        return false;
    }
}
