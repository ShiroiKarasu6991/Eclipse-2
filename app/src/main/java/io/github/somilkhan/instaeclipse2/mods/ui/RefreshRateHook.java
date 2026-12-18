package io.github.somilkhan.instaeclipse2.mods.ui;

import android.app.Activity;
import android.view.Display;
import android.view.Window;
import android.view.WindowManager;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

import io.github.somilkhan.instaeclipse2.compat.XC_MethodHook;
import io.github.somilkhan.instaeclipse2.compat.XposedHelpers;
import io.github.somilkhan.instaeclipse2.utils.core.JitGuard;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker;
import io.github.somilkhan.instaeclipse2.utils.log.ModuleLog;

/**
 * Refresh rate control: asks Android to run each Instagram window at the display's fastest mode
 * (or at a chosen cap of 60 / 90 / 120 Hz) at the resolution it is on now.
 *
 * <p>Android picks a rate for every window, and a phone with a 120 Hz panel often settles an app on
 * 60 or 90 Hz. A window can ask for a display mode by id ({@code preferredDisplayModeId}, API 23),
 * which is a request, not an order: battery saver or a per-app cap in the maker's settings can
 * still hold Instagram lower. The mode asked for has the same pixel size as the current one, so the
 * screen never changes resolution, only its rate.
 *
 * <p>The request is made as each activity resumes. Turning the switch off puts back the
 * no-preference value, but only on windows this class asked for.
 *
 * <p>Ported from HushGram's {@code misc/RefreshRate.java} (fastest mode by id, same resolution,
 * own requests tracked in a weak map). Gated by {@link #featureFlagValue()}, which returns false
 * until a settings switch for the feature is wired in.
 */
public final class RefreshRateHook {

    private static final String TAG = "(Eclipse2|RefreshRate) ";

    /** Windows this class set a mode on, so turning it off only undoes its own request. */
    private static final Map<Activity, Integer> ASKED =
            Collections.synchronizedMap(new WeakHashMap<>());

    /**
     * Half a hertz of slack when comparing rates: Android reports a 60 Hz mode as 59.94 and a
     * 120 Hz one as 119.88, and two modes that close are the same rate for a person.
     */
    static final float RATE_SLACK = 0.5f;

    private RefreshRateHook() {}

    /** The feature switch. */
    static boolean featureFlagValue() {
        return io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags.highestRefreshRate;
    }

    /**
     * Wiring point: the most hertz a window may run at (60 / 90 / 120), or 0 for no cap, which
     * asks for the display's fastest mode.
     */
    static float limitHz() {
        return io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags.refreshRateLimit;
    }

    /** A display mode: its id, its pixel size and its rate. Plain values so tests need no Android. */
    public static final class Mode {
        final int id;
        final int width;
        final int height;
        final float hertz;

        public Mode(int id, int width, int height, float hertz) {
            this.id = id;
            this.width = width;
            this.height = height;
            this.hertz = hertz;
        }
    }

    // ── Install ───────────────────────────────────────────────────────────────

    /** Hooks each activity's resume and destroy. Called once from the module's hook setup. */
    public static void install() {
        try {
            XposedHelpers.findAndHookMethod(Activity.class, "onResume", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    JitGuard.tick(param.method);
                    apply((Activity) param.thisObject);
                }
            });
            XposedHelpers.findAndHookMethod(Activity.class, "onDestroy", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    JitGuard.tick(param.method);
                    ASKED.remove((Activity) param.thisObject);
                }
            });
            ModuleLog.line(TAG + "✅ hook installed");
            FeatureStatusTracker.setHooked("RefreshRate");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "❌ install: " + t);
        }
    }

    // ── Applying ─────────────────────────────────────────────────────────────

    /** Sets or puts back the mode for {@code activity}'s window. Never throws. */
    static void apply(Activity activity) {
        try {
            Window window = activity.getWindow();
            if (window == null) return;
            WindowManager.LayoutParams params = window.getAttributes();
            if (!featureFlagValue()) {
                Integer ours = ASKED.remove(activity);
                // Only a window this class set, and only while it still holds this class's request.
                if (ours != null && params.preferredDisplayModeId == ours) {
                    params.preferredDisplayModeId = 0;
                    window.setAttributes(params);
                }
                return;
            }
            int[] current = new int[1];
            Mode[] modes = modesOf(activity, current);
            int id = bestModeId(current[0], modes, limitHz());
            if (id == 0 || params.preferredDisplayModeId == id) return;
            params.preferredDisplayModeId = id;
            window.setAttributes(params);
            ASKED.put(activity, id);
        } catch (Throwable failure) {
            ModuleLog.line(TAG + "❌ mode request: " + failure);
        }
    }

    /** What {@code activity}'s display can run, its current mode's id in {@code currentId[0]}, or null. */
    static Mode[] modesOf(Activity activity, int[] currentId) {
        try {
            return displayModes(activity.getWindowManager().getDefaultDisplay(), currentId);
        } catch (Throwable t) {
            return null;
        }
    }

    /** What {@code display} can run, its current mode's id in {@code currentId[0]}, or null. */
    static Mode[] displayModes(Display display, int[] currentId) {
        if (display == null) return null;
        Display.Mode[] supported = display.getSupportedModes();
        Display.Mode now = display.getMode();
        if (supported == null || now == null) return null;
        currentId[0] = now.getModeId();
        Mode[] out = new Mode[supported.length];
        for (int i = 0; i < supported.length; i++) {
            Display.Mode mode = supported[i];
            if (mode == null) continue;
            out[i] = new Mode(mode.getModeId(), mode.getPhysicalWidth(),
                    mode.getPhysicalHeight(), mode.getRefreshRate());
        }
        return out;
    }

    // ── Pure logic (unit-tested on the JVM) ──────────────────────────────────

    /**
     * The id of the fastest mode among those with {@code current}'s pixel size and no more than
     * {@code limitHz} hertz, {@code current} itself when nothing qualifies, or 0 (no preference)
     * when {@code current} isn't in {@code modes}. A {@code limitHz} of 0 or less means no cap.
     * The first of equal rates wins, so the answer doesn't move between calls.
     */
    static int bestModeId(int current, Mode[] modes, float limitHz) {
        if (modes == null) return 0;
        Mode now = null;
        for (Mode mode : modes) if (mode != null && mode.id == current) now = mode;
        if (now == null) return 0;
        Mode best = null;
        for (Mode mode : modes) {
            if (mode == null || mode.width != now.width || mode.height != now.height) continue;
            if (limitHz > 0 && mode.hertz > limitHz + RATE_SLACK) continue;
            if (best == null || mode.hertz > best.hertz + RATE_SLACK) best = mode;
        }
        // A cap below every mode keeps the window where it is: no mode is a valid answer.
        return best == null ? now.id : best.id;
    }
}
