package io.github.somilkhan.instaeclipse2.mods.misc;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.widget.Toast;

import org.luckypray.dexkit.DexKitBridge;

import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntConsumer;

import io.github.somilkhan.instaeclipse2.compat.XC_MethodHook;
import io.github.somilkhan.instaeclipse2.compat.XposedBridge;
import io.github.somilkhan.instaeclipse2.mods.misc.CommentGifFavorites.Favorite;
import io.github.somilkhan.instaeclipse2.mods.misc.CommentGifFavorites.MenuPlan;
import io.github.somilkhan.instaeclipse2.utils.dialog.IeDialog;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags;
import io.github.somilkhan.instaeclipse2.utils.log.ModuleLog;
import io.github.somilkhan.instaeclipse2.utils.toast.IeToast;

/**
 * Favorite comment GIFs, added as rows of Eclipse 2's own comment popup: Add to favorite GIFs
 * (or Remove from it) and the list of kept ones. Ported from HushGram's
 * {@code CommentGifFavorites.rows} / {@code GifReplyRow}
 * (extensions/instagram/.../comment/, #931), reduced to the part that is safe here.
 *
 * <p>HushGram appends rows to Instagram's own comment menu and replies with the GIF through
 * Instagram's Reply and GIF send. Eclipse 2 has no native row injection, and the GIF reply needs
 * the comment screen's target/reply/send model (HushGram's {@code CommentGifReplyNative}) which
 * is not reverse-engineered here. So the rows go into the popup CommentCopyHook already builds,
 * and a listed favorite can be copied instead of sent as a reply.
 *
 * <p>The popup is built inside {@code CommentCopyHook.showCopyPopup}, which hands the dialog its
 * rows through {@link IeDialog#choices}. This hook remembers the media of the popup being built
 * and appends its rows when that dialog gets its choices: no edit to CommentCopyHook, and no
 * second popup. Everything fails open: a null context, an odd dialog or any failure leaves the
 * original rows exactly as they were.
 */
public final class CommentGifFavoritesHook {

    private static final String TAG = "(Eclipse2|CommentGifFavorites) ";

    /** How long a popup's media waits for its dialog's choices call. */
    private static final long PENDING_MS = 5000;

    /**
     * The feature switch. Wiring: {@code return FeatureFlags.enableCommentGifFavorites;}
     * (a volatile boolean, false by default, saved/loaded by SettingsManager like
     * {@code enableCommentPhotoZoom}). False for now: this branch adds the feature without
     * touching the shared flag files.
     */
    static boolean featureFlagValue() {
        return FeatureFlags.enableCommentGifFavorites;
    }

    /** Popup media waiting for the dialog that shows it. */
    private static volatile Pending pending;

    private static final class Pending {
        final Context context;
        final List<String> media;
        final long at;

        Pending(Context context, List<String> media, long at) {
            this.context = context;
            this.media = media;
            this.at = at;
        }
    }

    public void install(DexKitBridge bridge, ClassLoader classLoader) {
        // Installed always, like CommentPhotoZoomHook: the switch is read at runtime, so turning
        // the feature on in settings does not need a hook reinstall.
        boolean ok = true;
        try {
            Method popup = CommentCopyHook.class.getDeclaredMethod("showCopyPopup",
                    Context.class, String.class, List.class, String.class, String[].class);
            XposedBridge.hookMethod(popup, SHOW_POPUP);
        } catch (Throwable t) {
            ok = false;
            ModuleLog.line(TAG + "❌ popup hook: " + t);
        }
        try {
            Method choices = IeDialog.class.getDeclaredMethod("choices",
                    CharSequence[].class, int.class, IntConsumer.class);
            XposedBridge.hookMethod(choices, CHOICES);
        } catch (Throwable t) {
            ok = false;
            ModuleLog.line(TAG + "❌ choices hook: " + t);
        }
        if (ok) io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker.setHooked("CommentGifFavorites");
    }

    /** Remembers the media of the popup CommentCopyHook is building. */
    private static final XC_MethodHook SHOW_POPUP = new XC_MethodHook() {
        @Override
        protected void beforeHookedMethod(MethodHookParam param) {
            if (!featureFlagValue()) return;
            try {
                if (!(param.args[0] instanceof Context context)) return;
                if (!(param.args[2] instanceof List<?> media)) return;
                List<String> addresses = new ArrayList<>();
                for (Object item : media) {
                    if (item instanceof String address) addresses.add(address);
                }
                pending = new Pending(context, addresses, System.currentTimeMillis());
            } catch (Throwable ignored) {
                // no rows from an unreadable popup
            }
        }
    };

    /** Appends the favorite rows to the popup's choices, once. */
    private static final XC_MethodHook CHOICES = new XC_MethodHook() {
        @Override
        @SuppressWarnings("unchecked")
        protected void beforeHookedMethod(MethodHookParam param) {
            Pending popup = pending;
            pending = null;
            if (popup == null || !featureFlagValue()) return;
            if (System.currentTimeMillis() - popup.at > PENDING_MS) return;
            try {
                File folder = folder(popup.context);
                MenuPlan plan = CommentGifFavorites.plan(folder, popup.media);
                if (plan.candidateKey == null && plan.kept == 0) return;
                if (!(param.args[0] instanceof CharSequence[] existing)) return;
                if (!(param.args[2] instanceof IntConsumer original)) return;

                Context context = popup.context;
                List<CharSequence> labels = new ArrayList<>(Arrays.asList(existing));
                List<Runnable> actions = new ArrayList<>();
                if (plan.candidateKey != null) {
                    Favorite candidate = CommentGifFavorites.candidate(
                            null, popup.media, System.currentTimeMillis());
                    if (candidate != null) {
                        labels.add(plan.favorite ? "Remove from favorite GIFs" : "Add to favorite GIFs");
                        actions.add(() -> toggle(context, candidate));
                    }
                }
                if (plan.kept > 0) {
                    labels.add("Favorite GIFs (" + plan.kept + ")");
                    actions.add(() -> openFavorites(context));
                }
                if (actions.isEmpty()) return;

                int base = existing.length;
                param.args[0] = labels.toArray(new CharSequence[0]);
                param.args[2] = (IntConsumer) which -> {
                    if (which < base) original.accept(which);
                    else if (which - base < actions.size()) actions.get(which - base).run();
                };
            } catch (Throwable t) {
                ModuleLog.line(TAG + "❌ rows: " + t);
            }
        }
    };

    // ── Row actions ────────────────────────────────────────────────────────

    private static void toggle(Context context, Favorite candidate) {
        try {
            File folder = folder(context);
            if (CommentGifFavorites.has(folder, candidate.key)) {
                CommentGifFavorites.remove(folder, candidate.key);
                toast(context, "Removed from favorite GIFs");
            } else if (CommentGifFavorites.add(folder, candidate)) {
                toast(context, "Added to favorite GIFs");
            } else {
                toast(context, "No room for more favorite GIFs");
            }
        } catch (Throwable t) {
            ModuleLog.line(TAG + "❌ toggle: " + t);
            toast(context, "Couldn't update favorite GIFs");
        }
    }

    private static void openFavorites(Context context) {
        try {
            List<Favorite> kept = CommentGifFavorites.list(folder(context));
            if (kept.isEmpty()) {
                toast(context, "No favorite GIFs yet");
                return;
            }
            CharSequence[] labels = new CharSequence[kept.size()];
            for (int i = 0; i < kept.size(); i++) {
                labels[i] = CommentGifFavorites.displayName(kept.get(i));
            }
            new IeDialog(context).title("Favorite GIFs")
                    .choices(labels, -1, which -> openFavorite(context, kept.get(which)))
                    .show();
        } catch (Throwable t) {
            ModuleLog.line(TAG + "❌ list: " + t);
        }
    }

    private static void openFavorite(Context context, Favorite favorite) {
        try {
            CharSequence[] labels = {"Copy GIF link", "Remove from favorites"};
            new IeDialog(context).title(CommentGifFavorites.displayName(favorite))
                    .choices(labels, -1, which -> {
                        if (which == 0) copy(context, favorite);
                        else if (CommentGifFavorites.remove(folder(context), favorite.key)) {
                            toast(context, "Removed from favorite GIFs");
                        }
                    })
                    .show();
        } catch (Throwable t) {
            ModuleLog.line(TAG + "❌ favorite: " + t);
        }
    }

    private static void copy(Context context, Favorite favorite) {
        try {
            if (favorite.addresses.isEmpty()) return;
            ClipboardManager clipboard =
                    (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard == null) return;
            clipboard.setPrimaryClip(ClipData.newPlainText("gif", favorite.addresses.get(0)));
            toast(context, "GIF link copied");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "❌ copy: " + t);
        }
    }

    private static File folder(Context context) {
        return CommentGifFavorites.folder(context.getFilesDir());
    }

    private static void toast(Context context, String text) {
        IeToast.makeText(context, text, Toast.LENGTH_SHORT).show();
    }
}
