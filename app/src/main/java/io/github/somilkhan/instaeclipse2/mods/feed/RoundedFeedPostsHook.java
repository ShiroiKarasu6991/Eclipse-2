package io.github.somilkhan.instaeclipse2.mods.feed;

import android.annotation.SuppressLint;
import android.graphics.Outline;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;

import io.github.somilkhan.instaeclipse2.xposedcompat.XC_MethodHook;
import io.github.somilkhan.instaeclipse2.xposedcompat.XposedBridge;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker;
import io.github.somilkhan.instaeclipse2.utils.log.ModuleLog;

/**
 * Rounded feed posts (#276): the corners of a post's photo or video are rounded to the chosen
 * radius.
 *
 * <p>Every post's media sits in a MediaFrameLayout (id media_group, a named class). Each one gets a
 * layout listener when it is created; on layout the post's outermost media view (the video_container
 * host around it when there is one, so overlays are clipped too) is clipped to a rounded outline.
 * No view tree is walked, so a feed full of playing videos costs nothing extra.
 */
public final class RoundedFeedPostsHook {

    private static final String MEDIA_FRAME = "com.instagram.ui.widget.framelayout.MediaFrameLayout";
    /** Tag on the clipped view: the radius applied, in pixels. */
    private static final int RADIUS_TAG = 0x7e1e0276;

    /** Every view this hook clipped, so turning the corners off restores all of them. */
    private static final TrackedViews<View> CLIPPED = new TrackedViews<>();

    /**
     * Weakly tracks what an action was applied to, so the action can be undone on all of it
     * later. Entries are held weakly: a recycled view that is no longer referenced drops out.
     */
    static final class TrackedViews<T> {
        private final Set<T> items = Collections.synchronizedSet(
                Collections.newSetFromMap(new WeakHashMap<>()));

        void add(T item) { items.add(item); }

        /**
         * Runs {@code undo} once for every tracked item and empties the set, so a second call
         * never undoes the same item twice. Returns how many items were tracked.
         */
        int drain(Consumer<T> undo) {
            synchronized (items) {
                int count = items.size();
                for (T item : items) undo.accept(item);
                items.clear();
                return count;
            }
        }
    }

    private static int videoContainerId = -1;

    private RoundedFeedPostsHook() {}

    public static void install(ClassLoader cl) {
        try {
            Class<?> frame = cl.loadClass(MEDIA_FRAME);
            View.OnLayoutChangeListener onLayout = (v, l, t, r, b, ol, ot, or, ob) -> apply(v);
            XposedBridge.hookAllConstructors(frame, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) { io.github.somilkhan.instaeclipse2.utils.core.JitGuard.tick(param.method);
                    if (param.thisObject instanceof View v) v.addOnLayoutChangeListener(onLayout);
                }
            });
            FeatureStatusTracker.setHooked("RoundedFeedPosts");
            ModuleLog.line("(Eclipse2|RoundedPosts) ✅ hooked " + MEDIA_FRAME);
        } catch (Throwable t) {
            ModuleLog.line("(Eclipse2|RoundedPosts) ❌ " + t);
        }
    }

    /** The view to clip: the outermost video_container around the media frame, else the frame. */
    @SuppressLint("DiscouragedApi")
    private static View target(View frame) {
        if (videoContainerId == -1) {
            videoContainerId = frame.getResources().getIdentifier("video_container", "id", frame.getContext().getPackageName());
        }
        View best = frame;
        android.view.ViewParent p = frame.getParent();
        for (int depth = 0; p instanceof View pv && depth < 4; depth++, p = pv.getParent()) {
            if (videoContainerId != 0 && pv.getId() == videoContainerId
                    && pv.getWidth() == frame.getWidth() && pv.getHeight() == frame.getHeight()) best = pv;
        }
        return best;
    }

    private static void apply(View frame) {
        try {
            if (FeatureFlags.feedCornerRadius <= 0) {
                clearClipped();
                return;
            }
            View v = target(frame);
            float radius = FeatureFlags.feedCornerRadius * v.getResources().getDisplayMetrics().density;
            Object applied = v.getTag(RADIUS_TAG);
            if (applied instanceof Float f && f == radius && v.getClipToOutline()) return;
            v.setTag(RADIUS_TAG, radius);
            v.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
                }
            });
            v.setClipToOutline(true);
            v.invalidateOutline();
            CLIPPED.add(v);
        } catch (Throwable ignored) {}
    }

    /** A corner setting changed: already laid-out posts are restored the moment it is off. */
    public static void onSettingsChanged() {
        if (FeatureFlags.feedCornerRadius <= 0) clearClipped();
    }

    /** Restores every tracked view to its own outline and forgets them. */
    private static void clearClipped() {
        CLIPPED.drain(v -> {
            if (v.getTag(RADIUS_TAG) == null) return; // already restored by an earlier sweep
            v.setTag(RADIUS_TAG, null);
            v.setClipToOutline(false);
            v.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
        });
    }
}
