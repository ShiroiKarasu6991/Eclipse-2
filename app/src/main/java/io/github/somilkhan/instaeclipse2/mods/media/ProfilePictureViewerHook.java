package io.github.somilkhan.instaeclipse2.mods.media;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.concurrent.ExecutorService;

import io.github.somilkhan.instaeclipse2.R;
import io.github.somilkhan.instaeclipse2.compat.XC_MethodHook;
import io.github.somilkhan.instaeclipse2.compat.XposedHelpers;
import io.github.somilkhan.instaeclipse2.mods.feed.ZoomableImageView;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags;
import io.github.somilkhan.instaeclipse2.utils.i18n.I18n;
import io.github.somilkhan.instaeclipse2.utils.log.ModuleLog;
import io.github.somilkhan.instaeclipse2.utils.toast.IeToast;

/**
 * Profile picture viewer: a long-press on the expanded profile picture opens it full screen on
 * black, with pinch / drag / double-tap zoom, its pixel size, a Download (save) action and Close.
 *
 * <p>Ported from HushGram's {@code ProfilePictureViewer}: the picture is fetched from the address
 * the image view already holds into memory (bounded size, power-of-two sampling for very large
 * pictures), never touching the account. Save goes through the module's normal downloader
 * ({@link FeedVideoDownloadHook#downloadAndSave}), so a custom download folder works the same as
 * for every other media download.
 *
 * <p>Entry point: Instagram's {@code expanded_profile_pic} view, the same one the profile picture
 * downloader uses. While Profile Download is enabled it keeps its own long-press viewer, so this
 * one only attaches when that feature is off - no double handling, whatever the hook order.
 *
 * <p>Gated by {@link #featureFlagValue()}, which returns false until a settings switch for the
 * feature is wired in.
 */
public final class ProfilePictureViewerHook {

    private static final String TAG = "(Eclipse2|ProfileViewer) ";

    /** The most a profile picture may hold; Instagram's largest is well under a megabyte. */
    static final long MAX_BYTES = 16L * 1024 * 1024;

    /** The longest side decoded. A larger picture is read at a half, a quarter and so on. */
    static final int MAX_SIDE = 4096;

    private static final String IMAGE_URL = "com.instagram.common.typedurl.ImageUrl";

    /** Cached resource id of "expanded_profile_pic"; 0 = not resolved yet. */
    private static volatile int expandedPicViewId;

    /** Serializes the viewer's fetch and save work: one picture at a time, threads exit when idle. */
    private static final ExecutorService LOADER = MediaHttp.newDownloadExecutor(1);

    private static Handler mainHandler() {
        return MainHolder.HANDLER;
    }

    /** Made on first use: the class also loads in plain-JVM unit tests, where a Handler can't. */
    private static final class MainHolder {
        static final Handler HANDLER = new Handler(Looper.getMainLooper());
    }

    private ProfilePictureViewerHook() {}

    /** The feature switch. */
    static boolean featureFlagValue() {
        return FeatureFlags.enableProfilePictureViewer;
    }

    // ── Install ───────────────────────────────────────────────────────────────

    /**
     * Hooks view attachment and, while the feature is on, gives the expanded profile picture its
     * long-press. Called once from the module's hook setup.
     */
    public static void install() {
        try {
            XposedHelpers.findAndHookMethod(View.class, "onAttachedToWindow", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    io.github.somilkhan.instaeclipse2.utils.core.JitGuard.tick(param.method);
                    try {
                        onViewAttached((View) param.thisObject);
                    } catch (Throwable t) {
                        ModuleLog.line(TAG + "❌ attach: " + t);
                    }
                }
            });
            ModuleLog.line(TAG + "✅ hook installed");
            io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker.setHooked("ProfilePictureViewer");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "❌ install: " + t);
        }
    }

    private static void onViewAttached(View view) {
        if (!featureFlagValue()) return;
        // The profile picture downloader keeps its own viewer on this long-press while enabled.
        if (FeatureFlags.enableProfileDownload) return;
        if (view.getId() == View.NO_ID) return;

        if (expandedPicViewId != 0) {
            if (view.getId() != expandedPicViewId) return;
        } else {
            try {
                if (!"expanded_profile_pic".equals(view.getResources().getResourceEntryName(view.getId()))) {
                    return;
                }
                expandedPicViewId = view.getId();
            } catch (Throwable ignored) {
                return;
            }
        }

        view.setOnLongClickListener(v -> {
            if (!featureFlagValue()) return false;
            Context context = v.getContext();
            String url = extractUrl(v);
            if (url == null) {
                IeToast.makeText(context, I18n.t(context, R.string.ig_toast_profile_pic_url_not_found),
                        Toast.LENGTH_SHORT).show();
                return true;
            }
            Activity activity = activityFrom(context);
            open(context, url, activity != null ? accountFrom(activity) : null);
            return true;
        });
    }

    // ── Viewer ────────────────────────────────────────────────────────────────

    /**
     * Opens the viewer for {@code url} over {@code context}'s activity. Public so a menu entry can
     * open it too once wired. Does nothing for a non-http address or without an activity.
     */
    public static void open(Context context, String url, String username) {
        String address = usableUrl(url);
        if (address == null) return;
        Activity activity = context instanceof Activity ? (Activity) context : activityFrom(context);
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler().post(() -> open(activity, address, username));
            return;
        }
        try {
            showViewer(activity, address, username);
        } catch (Throwable t) {
            ModuleLog.line(TAG + "❌ viewer: " + t);
        }
    }

    @SuppressWarnings("deprecation")
    private static void showViewer(Activity activity, String url, String username) {
        Ui ui = Ui.of(activity);
        Dialog dialog = new Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        FrameLayout root = new FrameLayout(activity);
        root.setBackgroundColor(ui.background);

        ZoomableImageView image = new ZoomableImageView(activity);
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        image.setOnDismissRequest(dialog::dismiss);
        root.addView(image, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        ProgressBar spinner = new ProgressBar(activity);
        if (spinner.getIndeterminateDrawable() != null) {
            spinner.getIndeterminateDrawable().setTint(ui.text);
        }
        root.addView(spinner, centered());

        LinearLayout bar = new LinearLayout(activity);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(ui.pad, ui.gap, ui.pad, ui.pad);

        TextView size = new TextView(activity);
        size.setTextColor(ui.sub);
        size.setTextSize(12);
        size.setSingleLine(true);
        bar.addView(size, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        TextView close = actionButton(activity, I18n.t(activity, R.string.ig_dialog_close), ui, false);
        close.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams closeSize = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        closeSize.setMarginEnd(ui.gap);
        bar.addView(close, closeSize);

        TextView download = actionButton(activity, I18n.t(activity, R.string.ig_download_choice_title), ui, true);
        download.setEnabled(false);
        download.setAlpha(0.4f);
        download.setOnClickListener(v -> {
            if (download.isEnabled()) save(activity, url, username);
        });
        bar.addView(download, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(bar, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM));

        root.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(0, insets.getSystemWindowInsetTop(), 0, insets.getSystemWindowInsetBottom());
            return insets;
        });

        dialog.setContentView(root);
        fill(dialog.getWindow(), ui.background);

        Load load = new Load();
        dialog.setOnDismissListener(dismissed -> {
            load.close();
            image.setImageDrawable(null);
        });
        dialog.show();
        root.requestApplyInsets();

        LOADER.execute(() -> {
            Bitmap bitmap = fetch(url, load);
            mainHandler().post(() -> {
                if (load.closed || !dialog.isShowing() || activity.isFinishing() || activity.isDestroyed()) return;
                spinner.setVisibility(View.GONE);
                if (bitmap == null) {
                    IeToast.makeText(activity, I18n.t(activity, R.string.ig_toast_profile_pic_url_not_found),
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                image.setImageBitmap(bitmap);
                size.setText(bitmap.getWidth() + " × " + bitmap.getHeight());
                download.setEnabled(true);
                download.setAlpha(1f);
            });
        });
    }

    private static FrameLayout.LayoutParams centered() {
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.CENTER;
        return params;
    }

    /** A full screen window of {@code color}, drawn under the system bars the root insets back. */
    @SuppressWarnings("deprecation")
    private static void fill(Window window, int color) {
        if (window == null) return;
        window.setBackgroundDrawable(new ColorDrawable(color));
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        window.setStatusBarColor(color);
        window.setNavigationBarColor(color);
        window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
                | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false);
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            window.setNavigationBarContrastEnforced(false);
        }
    }

    private static TextView actionButton(Context context, String label, Ui ui, boolean filled) {
        TextView button = new TextView(context);
        button.setText(label);
        button.setTextSize(15);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setGravity(Gravity.CENTER);
        button.setTextColor(filled ? ui.onAccent : ui.text);
        GradientDrawable background = new GradientDrawable();
        background.setColor(filled ? ui.accent : ui.pill);
        background.setCornerRadius(ui.radius);
        button.setBackground(background);
        button.setPadding(ui.pad, ui.gap, ui.pad, ui.gap);
        button.setMinHeight(ui.touch);
        button.setMinWidth(ui.touch);
        button.setClickable(true);
        button.setFocusable(true);
        return button;
    }

    // ── Loading and saving ────────────────────────────────────────────────────

    /** A running fetch the viewer can stop when it closes. */
    static final class Load {
        volatile boolean closed;
        volatile HttpURLConnection connection;

        /** Stops the fetch: a read in flight fails and the answer is dropped. */
        void close() {
            closed = true;
            HttpURLConnection conn = connection;
            if (conn == null) return;
            // Closing a connection can touch the network, so it never runs on the main thread.
            Thread thread = new Thread(conn::disconnect, "Eclipse2-ProfileViewer-cancel");
            thread.setDaemon(true);
            thread.start();
        }
    }

    /**
     * The picture at {@code url}, decoded at a power of two below its size when its longer side
     * is past {@link #MAX_SIDE}. Blocking; call off the main thread. Null on any failure.
     */
    static Bitmap fetch(String url, Load load) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            MediaHttp.applyTimeouts(conn);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36");
            if (load != null) load.connection = conn;
            conn.connect();
            if (load != null && load.closed) return null;
            byte[] bytes;
            try (InputStream in = conn.getInputStream()) {
                bytes = readAtMost(in, MAX_BYTES);
            }
            if (bytes == null || (load != null && load.closed)) return null;
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, MAX_SIDE);
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
        } catch (Throwable t) {
            if (load == null || !load.closed) ModuleLog.line(TAG + "❌ fetch: " + t);
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static void save(Context context, String url, String username) {
        String filename = FeedVideoDownloadHook.buildFilename(username, "profile", null, false);
        IeToast.makeText(context, I18n.t(context, R.string.ig_toast_downloading_profile_pic),
                Toast.LENGTH_SHORT).show();
        LOADER.execute(() -> {
            try {
                boolean delegated = FeedVideoDownloadHook.downloadAndSave(context, url, filename, false, username);
                if (!delegated) {
                    mainHandler().post(() -> IeToast.makeText(context,
                            I18n.t(context, R.string.ig_toast_profile_pic_saved), Toast.LENGTH_SHORT).show());
                }
            } catch (Throwable t) {
                ModuleLog.line(TAG + "❌ download: " + t);
                mainHandler().post(() -> IeToast.makeText(context,
                        I18n.t(context, R.string.ig_toast_download_failed, t.getMessage()),
                        Toast.LENGTH_SHORT).show());
            }
        });
    }

    // ── Pure logic (unit-tested on the JVM) ──────────────────────────────────

    /**
     * The smallest power of two that brings a {@code width} by {@code height} picture's longer
     * side to {@code most} or under. 1 when the picture already fits.
     */
    static int sampleSize(int width, int height, int most) {
        int longer = Math.max(width, height);
        int sample = 1;
        // Ceil division: 16385 at a sample of 4 is 4097 px, not the floored 4096.
        while (most > 0 && (longer + sample - 1) / sample > most) sample *= 2;
        return sample;
    }

    /** {@code url} trimmed when it is an http(s) address, else null. */
    static String usableUrl(String url) {
        if (url == null) return null;
        String trimmed = url.trim();
        String lower = trimmed.toLowerCase(Locale.US);
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return null;
        return trimmed;
    }

    /**
     * Everything {@code in} holds, or null as soon as it is more than {@code max} bytes.
     * Reads to the end; the stream is not closed here.
     */
    static byte[] readAtMost(InputStream in, long max) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[32768];
        long total = 0;
        int read;
        while ((read = in.read(buffer)) != -1) {
            total += read;
            if (total > max) return null;
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    /** A title like {@code username} or {@code @username} as the account name, else null. */
    static String accountFromTitle(String title) {
        if (title == null) return null;
        String name = title.trim();
        if (name.startsWith("@")) name = name.substring(1);
        return looksLikeUsername(name) ? name : null;
    }

    private static boolean looksLikeUsername(String name) {
        return name != null && name.length() >= 1 && name.length() <= 30
                && name.matches("[a-zA-Z0-9._]+") && !name.matches("\\d+");
    }

    private static String accountFrom(Activity activity) {
        try {
            android.app.ActionBar bar = activity.getActionBar();
            String fromBar = bar == null || bar.getTitle() == null ? null : accountFromTitle(bar.getTitle().toString());
            if (fromBar != null) return fromBar;
        } catch (Throwable ignored) {
        }
        try {
            CharSequence title = activity.getTitle();
            return title == null ? null : accountFromTitle(title.toString());
        } catch (Throwable ignored) {
            return null;
        }
    }

    // ── Instagram glue ───────────────────────────────────────────────────────

    /** The activity behind {@code context}, or null. */
    static Activity activityFrom(Context context) {
        Context at = context;
        for (int depth = 0; depth < 10 && at != null; depth++) {
            if (at instanceof Activity) return (Activity) at;
            if (!(at instanceof ContextWrapper)) return null;
            at = ((ContextWrapper) at).getBaseContext();
        }
        return null;
    }

    /**
     * The picture's address from the profile picture view (an IgImageView): its typed URL when
     * the build still has that non-obfuscated getter, else any field typed ImageUrl, else a tag.
     */
    static String extractUrl(View view) {
        try {
            Method getter = findMethod(view.getClass(), "getTypedUrl");
            if (getter != null) {
                String url = usableUrl(urlOf(getter.invoke(view)));
                if (url != null) return url;
            }
        } catch (Throwable ignored) {
        }
        try {
            for (Class<?> type = view.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
                for (Field field : type.getDeclaredFields()) {
                    if (Modifier.isStatic(field.getModifiers()) || !IMAGE_URL.equals(field.getType().getName())) continue;
                    try {
                        field.setAccessible(true);
                        String url = usableUrl(urlOf(field.get(view)));
                        if (url != null) return url;
                    } catch (Throwable ignored) {
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            Object tag = view.getTag();
            if (tag instanceof Uri) return usableUrl(tag.toString());
            if (tag instanceof String) return usableUrl((String) tag);
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** ImageUrl.getUrl() when it is an http(s) address, else null. */
    private static String urlOf(Object imageUrl) {
        if (imageUrl == null) return null;
        try {
            Object result = imageUrl.getClass().getMethod("getUrl").invoke(imageUrl);
            return result instanceof String ? usableUrl((String) result) : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Method findMethod(Class<?> type, String name) {
        for (; type != null && type != Object.class; type = type.getSuperclass()) {
            try {
                Method method = type.getDeclaredMethod(name);
                method.setAccessible(true);
                return method;
            } catch (NoSuchMethodException ignored) {
            }
        }
        return null;
    }

    // ── Tokens ───────────────────────────────────────────────────────────────

    /**
     * The viewer's colors and spacing, read from the module's res/values tokens inside
     * Instagram. Plain framework values are only the last resort when that table is hidden.
     */
    static final class Ui {
        final int background, text, sub, accent, onAccent, pill;
        final int pad, gap, radius, touch;

        private Ui(int background, int text, int sub, int accent, int onAccent, int pill,
                int pad, int gap, int radius, int touch) {
            this.background = background;
            this.text = text;
            this.sub = sub;
            this.accent = accent;
            this.onAccent = onAccent;
            this.pill = pill;
            this.pad = pad;
            this.gap = gap;
            this.radius = radius;
            this.touch = touch;
        }

        static Ui of(Context context) {
            float density = context.getResources().getDisplayMetrics().density;
            int background = Color.BLACK, text = Color.WHITE, sub = 0xFF9A9AA0;
            int accent = 0xFF0095F6, onAccent = Color.BLACK, pill = 0x22FFFFFF;
            int pad = Math.round(16 * density), gap = Math.round(8 * density);
            int radius = Math.round(24 * density), touch = Math.round(48 * density);
            try {
                Resources res = I18n.moduleResources(context);
                android.content.res.Resources.Theme theme = context.getTheme();
                background = res.getColor(R.color.ie_background, theme);
                text = res.getColor(R.color.ie_on_surface, theme);
                sub = res.getColor(R.color.ie_on_surface_variant, theme);
                accent = res.getColor(R.color.ie_primary, theme);
                onAccent = res.getColor(R.color.ie_on_primary, theme);
                pill = res.getColor(R.color.ie_surface_variant, theme);
                pad = res.getDimensionPixelSize(R.dimen.space_16);
                gap = res.getDimensionPixelSize(R.dimen.space_8);
                radius = res.getDimensionPixelSize(R.dimen.radius_24);
                touch = res.getDimensionPixelSize(R.dimen.touch_target_min);
            } catch (Throwable t) {
                ModuleLog.line(TAG + "⚠️ module UI tokens unavailable, using plain fallbacks");
            }
            return new Ui(background, text, sub, accent, onAccent, pill, pad, gap, radius, touch);
        }
    }
}
