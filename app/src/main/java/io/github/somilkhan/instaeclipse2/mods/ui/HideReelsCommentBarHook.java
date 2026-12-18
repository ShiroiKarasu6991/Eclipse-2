package io.github.somilkhan.instaeclipse2.mods.ui;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.view.View;
import android.view.ViewGroup;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

import io.github.somilkhan.instaeclipse2.compat.XC_MethodHook;
import io.github.somilkhan.instaeclipse2.compat.XposedHelpers;
import io.github.somilkhan.instaeclipse2.utils.core.JitGuard;
import io.github.somilkhan.instaeclipse2.utils.log.ModuleLog;

/**
 * Hides the comment bar at the bottom of the Reels viewer.
 *
 * <p>Ported from Piko's {@code ReelsCommentBar}: the bar stays in the Reels tab itself
 * ({@code CLIPS_TAB}, {@code CLIPS_TAB_HOMECOMING}) and when the viewer source can't be read
 * ({@code UNKNOWN}); in every other surface the prompt is removed from its row and the row is
 * collapsed. The source is the {@code ClipsViewerSource} enum Instagram already keeps on the
 * viewer activity, read reflectively by type name (obfuscated field names are never assumed).
 *
 * <p>The feature is not wired yet: {@link #featureFlagValue()} is false, so {@link #install}
 * returns before doing anything. See the batch report for the exact wiring steps.
 */
public final class HideReelsCommentBarHook {

    private static final String TAG = "(Eclipse2|ReelsCommentBar) ";

    /** Id of the "Add a comment…" prompt; Instagram keeps this resource name stable. */
    static final String PROMPT_VIEW_ID = "comment_composer_text_view";

    /** The enum that says which surface opened the Reels viewer. */
    static final String VIEWER_SOURCE_CLASS = "com.instagram.clips.intf.ClipsViewerSource";

    /** Sources whose comment bar stays visible: the Reels tab, and an unreadable source. */
    private static final String[] KEEP_SOURCES = {"CLIPS_TAB", "CLIPS_TAB_HOMECOMING", "UNKNOWN"};

    /** Cached prompt view id; 0 = not resolved yet. */
    private static volatile int promptViewId;

    /** Rows that already carry the keep-hidden listener, so it is added once per row. */
    private static final java.util.Set<View> watchedRows =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    private HideReelsCommentBarHook() {
    }

    /**
     * Whether the feature is on.
     */
    static boolean featureFlagValue() {
        return io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags.hideReelsCommentBar;
    }

    /** Hooks view attachment; a no-op while {@link #featureFlagValue()} is off. */
    public static void install() {
        if (!featureFlagValue()) return;
        try {
            XposedHelpers.findAndHookMethod(View.class, "onAttachedToWindow", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    JitGuard.tick(param.method);
                    try {
                        onViewAttached((View) param.thisObject);
                    } catch (Throwable t) {
                        ModuleLog.line(TAG + "❌ attach: " + t);
                    }
                }
            });
            ModuleLog.line(TAG + "✅ hook installed");
            io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker.setHooked("HideReelsCommentBar");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "❌ install: " + t);
        }
    }

    private static void onViewAttached(View view) {
        if (view == null || !featureFlagValue()) return;
        if (!isPromptView(view)) return;
        Activity activity = activityOf(view.getContext());
        if (activity == null) return;
        String source = viewerSourceName(activity);
        if (!shouldHide(featureFlagValue(), source)) return;
        hidePrompt(view);
    }

    /** True for the comment prompt; the id is resolved once from its stable resource name. */
    private static boolean isPromptView(View view) {
        if (view.getId() == View.NO_ID) return false;
        if (promptViewId != 0) return view.getId() == promptViewId;
        try {
            if (!PROMPT_VIEW_ID.equals(view.getResources().getResourceEntryName(view.getId()))) {
                return false;
            }
            promptViewId = view.getId();
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** The activity a view lives in, or null. */
    static Activity activityOf(Context context) {
        Context c = context;
        while (c instanceof ContextWrapper) {
            if (c instanceof Activity) return (Activity) c;
            c = ((ContextWrapper) c).getBaseContext();
        }
        return null;
    }

    /** Name of the viewer source stored on the activity, or null when it can't be read. */
    static String viewerSourceName(Object owner) {
        return fieldEnumName(owner, VIEWER_SOURCE_CLASS);
    }

    /**
     * Name of the first instance enum field of {@code typeName}, walking the owner's class
     * hierarchy. Returns null when there is no such field (or it can't be read).
     */
    static String fieldEnumName(Object owner, String typeName) {
        if (owner == null || typeName == null) return null;
        for (Class<?> c = owner.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers())) continue;
                if (!f.getType().getName().equals(typeName)) continue;
                try {
                    f.setAccessible(true);
                    Object value = f.get(owner);
                    if (value instanceof Enum<?>) return ((Enum<?>) value).name();
                } catch (Throwable ignored) {
                    // an unreadable field is the same as no source
                }
            }
        }
        return null;
    }

    /**
     * Whether the comment bar is hidden for this viewer source. Mirrors Piko's
     * {@code shouldHide}: off when the feature is off, when the source is unknown, or on the
     * Reels tab (where the inline bar belongs to the tab, not to an opened reel).
     */
    static boolean shouldHide(boolean enabled, String sourceName) {
        if (!enabled || sourceName == null) return false;
        for (String keep : KEEP_SOURCES) {
            if (keep.equals(sourceName)) return false;
        }
        return true;
    }

    private static void hidePrompt(View prompt) {
        removePrompt(prompt, null, null);
    }

    /**
     * Removes the prompt from its row. With no action label or description the whole row is
     * collapsed too, and the outer frame is allowed to shrink to its remaining content.
     */
    static void removePrompt(View prompt, Integer actionLabel, Integer actionDescription) {
        if (prompt == null || !(prompt.getParent() instanceof ViewGroup)) return;
        ViewGroup row = (ViewGroup) prompt.getParent();
        row.removeView(prompt);
        if (!collapseRow(actionLabel, actionDescription)) return;
        row.setVisibility(View.GONE);
        keepRowHidden(row);
        if (row.getParent() instanceof View) {
            View frame = (View) row.getParent();
            ViewGroup.LayoutParams params = frame.getLayoutParams();
            if (params != null) {
                params.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                frame.setLayoutParams(params);
            }
        }
    }

    /** Instagram can show the row again when the active reel changes; keep it collapsed. */
    private static void keepRowHidden(ViewGroup row) {
        if (!watchedRows.add(row)) return;
        row.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (featureFlagValue() && v.getVisibility() != View.GONE) v.setVisibility(View.GONE);
        });
    }

    /** The row is collapsed only when there is no action button to keep. */
    static boolean collapseRow(Integer actionLabel, Integer actionDescription) {
        return actionLabel == null && actionDescription == null;
    }
}
