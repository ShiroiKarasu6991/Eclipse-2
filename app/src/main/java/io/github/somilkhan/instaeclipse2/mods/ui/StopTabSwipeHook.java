package io.github.somilkhan.instaeclipse2.mods.ui;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import io.github.somilkhan.instaeclipse2.compat.XC_MethodHook;
import io.github.somilkhan.instaeclipse2.compat.XposedBridge;
import io.github.somilkhan.instaeclipse2.utils.core.JitGuard;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker;
import io.github.somilkhan.instaeclipse2.utils.log.ModuleLog;
import io.github.somilkhan.instaeclipse2.utils.ui.ViewPager2Input;

/**
 * Stop tab swiping: the main tabs (Home, Search, Reels, DMs, Profile) change only on a tab tap,
 * never on a sideways swipe.
 *
 * <p>IG 447+ hosts the main tabs in a ViewPager2 ({@code swipeable_tab_view_pager}), and its inner
 * RecyclerView reads ViewPager2's user-input flag in {@code onInterceptTouchEvent}/{@code onTouchEvent}
 * before it takes a finger. While the switch is on this hook clears that flag and makes those two
 * methods answer "not handled" for touches on that pager, so a swipe there does nothing. The bottom
 * tab bar is a separate view, so taps still switch tabs; page content still gets every touch
 * because {@code onInterceptTouchEvent=false} lets the children handle it.
 *
 * <p>Fails open: switch off, pager not found yet, or anything thrown leaves Instagram's own
 * behaviour untouched. Every other pager keeps its answer.
 */
public final class StopTabSwipeHook {

    private static final String TAG = "(Eclipse2|StopTabSwipe) ";
    private static final String PAGER_ID_NAME = "swipeable_tab_view_pager";

    private StopTabSwipeHook() {}

    /**
     * The settings switch this hook is gated on.
     */
    static boolean featureFlagValue() {
        return FeatureFlags.stopTabSwipe;
    }

    // ---- pure decisions (unit-tested, no Android types) ----

    /**
     * What a pager's touch check should report. {@code enabled} is the pager's own input flag
     * (non-zero = it would take the touch), {@code mainTabsList} says the touch is on the main tabs'
     * list and {@code featureOn} is {@link #featureFlagValue()}. Only the main tabs' list is vetoed,
     * and only while the switch is on; everything else keeps the pager's answer.
     */
    static boolean input(int enabled, boolean mainTabsList, boolean featureOn) {
        if (enabled == 0) return false;
        return !(mainTabsList && featureOn);
    }

    /** True when a sweep should gate the pager: switch on and the pager id resolved. */
    static boolean shouldGate(boolean featureOn, int pagerId) {
        return featureOn && pagerId != 0;
    }

    /** True when a previously gated pager must be handed back (switch turned off again). */
    static boolean shouldRestore(boolean featureOn, boolean wasGated) {
        return !featureOn && wasGated;
    }

    // ---- view-level install ----

    private static final Set<View> watchedDecors =
            Collections.newSetFromMap(new WeakHashMap<>());
    private static final Set<View> pendingSweeps =
            Collections.newSetFromMap(new WeakHashMap<>());
    // Global layout fires many times per second on the feed; sweeps are coalesced like
    // DistractionFreeUIHook does, so the tree walk stays off the hot path.
    private static final long SWEEP_DEBOUNCE_MS = 400;

    private static int tabPagerId;
    private static boolean idsResolved;
    private static boolean touchHooked;
    private static boolean inputFlagLogged;

    /** The pager this hook last cleared the user-input flag on, so it can be given back. */
    private static WeakReference<View> gatedPager = new WeakReference<>(null);

    /**
     * Called from UIHookManager on every main/modal resume: applies the gate now and keeps it
     * applied through a one-time global-layout listener per window (IG rebuilds the pager as you
     * navigate and turns the input flag back on).
     */
    public static void watchActivity(final Activity a) {
        if (a == null) return;
        try {
            if (featureFlagValue() && !idsResolved) resolveIds(a);
            sweep(a);
            final View decor = a.getWindow() != null ? a.getWindow().getDecorView() : null;
            if (decor == null || !watchedDecors.add(decor)) return;
            decor.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
                if (!anyWork() || !pendingSweeps.add(decor)) return;
                decor.postDelayed(() -> {
                    pendingSweeps.remove(decor);
                    if (anyWork()) sweep(a);
                }, SWEEP_DEBOUNCE_MS);
            });
        } catch (Throwable ignored) {}
    }

    private static boolean anyWork() {
        return featureFlagValue() || gatedPager.get() != null;
    }

    private static void sweep(Activity a) {
        try {
            View root = a.getWindow() != null ? a.getWindow().getDecorView() : null;
            if (!(root instanceof ViewGroup)) return;
            boolean on = featureFlagValue();
            if (shouldGate(on, tabPagerId)) {
                View pager = findById((ViewGroup) root, tabPagerId);
                if (pager == null) return;
                gatedPager = new WeakReference<>(pager);
                hookPagerTouch(pager);
                if (!ViewPager2Input.setEnabled(pager, false) && !inputFlagLogged) {
                    inputFlagLogged = true;
                    // The touch gate below still blocks swipes; only the pager's own flag is unknown.
                    ModuleLog.line(TAG + "ViewPager2 user-input flag not resolved; touch gate still blocks swipes");
                }
            } else if (shouldRestore(on, gatedPager.get() != null)) {
                View pager = gatedPager.get();
                if (pager != null) ViewPager2Input.setEnabled(pager, true);
                gatedPager = new WeakReference<>(null);
            }
        } catch (Throwable ignored) {}
    }

    @SuppressLint("DiscouragedApi")
    private static void resolveIds(Activity a) {
        try {
            tabPagerId = a.getResources().getIdentifier(PAGER_ID_NAME, "id", a.getPackageName());
            idsResolved = true;
            ModuleLog.line(TAG + PAGER_ID_NAME + " id = " + (tabPagerId != 0 ? tabPagerId : "not found"));
        } catch (Throwable t) {
            ModuleLog.line(TAG + "⚠️ view id lookup failed: " + t);
        }
    }

    private static View findById(ViewGroup root, int id) {
        if (id == 0) return null;
        ArrayDeque<View> stack = new ArrayDeque<>();
        stack.push(root);
        while (!stack.isEmpty()) {
            View v = stack.pop();
            if (v.getId() == id) return v;
            if (v instanceof ViewGroup vg)
                for (int i = 0; i < vg.getChildCount(); i++) stack.push(vg.getChildAt(i));
        }
        return null;
    }

    /**
     * Hooks the pager's inner RecyclerView touch handlers, where ViewPager2 checks the input flag.
     * One hook per process is enough: it covers every instance of that class, and the gate reads
     * the switch live.
     */
    private static void hookPagerTouch(View pager) {
        if (touchHooked || !(pager instanceof ViewGroup g)) return;
        Class<?> inner = null;
        for (int i = 0; i < g.getChildCount() && inner == null; i++) {
            View c = g.getChildAt(i);
            if (c instanceof ViewGroup) inner = c.getClass();
        }
        if (inner == null) return;
        final WeakReference<View> mainPager = new WeakReference<>(pager);
        XC_MethodHook gate = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                JitGuard.tick(param.method);
                if (!(param.thisObject instanceof View self)) return;
                boolean mainTabsList = self.getParent() == mainPager.get();
                if (input(1, mainTabsList, featureFlagValue())) return; // pager keeps the touch
                param.setResult(false);
            }
        };
        int hooked = 0;
        for (String name : new String[]{"onInterceptTouchEvent", "onTouchEvent"}) {
            try {
                Method m = inner.getDeclaredMethod(name, MotionEvent.class);
                XposedBridge.hookMethod(m, gate);
                hooked++;
            } catch (Throwable ignored) {}
        }
        if (hooked > 0) {
            touchHooked = true;
            FeatureStatusTracker.setHooked("StopTabSwipe");
        }
        ModuleLog.line(TAG + "main tab pager touch gate on " + inner.getName() + ": " + hooked);
    }
}
