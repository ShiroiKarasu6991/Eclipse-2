package io.github.somilkhan.instaeclipse2.mods.misc;

import org.luckypray.dexkit.DexKitBridge;
import org.luckypray.dexkit.query.FindClass;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.ClassMatcher;
import org.luckypray.dexkit.query.matchers.FieldMatcher;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import org.luckypray.dexkit.result.ClassData;
import org.luckypray.dexkit.result.MethodData;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import io.github.somilkhan.instaeclipse2.compat.XC_MethodHook;
import io.github.somilkhan.instaeclipse2.compat.XposedBridge;
import io.github.somilkhan.instaeclipse2.Xposed.Module;
import io.github.somilkhan.instaeclipse2.utils.core.DexKitQueryCache;
import io.github.somilkhan.instaeclipse2.utils.core.JitGuard;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker;
import io.github.somilkhan.instaeclipse2.utils.log.ModuleLog;

/**
 * Loops the story that is playing: when a story item ends, it replays instead of moving on.
 *
 * <p>Instagram already knows how to loop a story, behind a server test. The story viewer's
 * completion handler (called when a photo's timer runs out and when a video finishes) asks a
 * private {@code (ReelItem)boolean} check whether the replay experiment applies; when it says
 * yes, Instagram restarts the photo timer and the progress bar itself and stays on the item.
 * The hook answers yes while the completion handler is running, so photos loop through
 * Instagram's own code path.
 *
 * <p>That path does not rewind videos, so right after the completion call the story video
 * player (field {@code mVideoPlayer}) is seeked back to 0 and resumed, but only while it still
 * holds the same item. The player has a relative and an absolute {@code (int)} seek; the
 * absolute one is the one whose implementation does not read the current position.
 *
 * <p>Enabled at runtime (hot toggle): the hooks are always installed and the callbacks read
 * {@link #enabled()}. This class is self-contained; the settings wiring is a separate task
 * (see {@link #featureFlagValue()}).
 */
public class LoopStoryHook {

    private static final String TAG = "(Eclipse2 | LoopStory): ";
    private static final String FEATURE = "LoopStories";
    private static final String FRAGMENT = "instagram.features.stories.fragment.ReelViewerFragment";

    private static final ThreadLocal<int[]> IN_COMPLETION = ThreadLocal.withInitial(() -> new int[1]);
    private static final ThreadLocal<boolean[]> FORCED = ThreadLocal.withInitial(() -> new boolean[1]);
    private static final AtomicBoolean RUNTIME_LOGGED = new AtomicBoolean();

    private static Field playerField;
    private static Method seekToMethod;
    private static Method resumeMethod; // interface (String, boolean)V

    // --- Settings wiring point -------------------------------------------------
    // The settings task replaces this body with `return FeatureFlags.loopStories;` after
    // adding the field. It is deliberately false until then: no shared file is edited here.
    /** Current value of the Story Loop setting. */
    static boolean featureFlagValue() {
        return false;
    }

    /** Whether the user turned Story Loop on. */
    static boolean enabled() {
        return featureFlagValue();
    }

    /** Whether a completion call at [depth] may force Instagram's replay check. */
    static boolean shouldForce(boolean featureEnabled, int depth) {
        return featureEnabled && depth > 0;
    }

    // --- Pure selection helpers (unit-tested) ----------------------------------

    /** One probed {@code (int)} seek method of a player implementation. */
    static final class SeekCandidate {
        final String name;
        final boolean readsPosition;

        SeekCandidate(String name, boolean readsPosition) {
            this.name = name;
            this.readsPosition = readsPosition;
        }
    }

    /**
     * The absolute seek's name: exactly one probed method must not read the current position.
     * Null when none or several qualify; the hook then leaves video rewind out instead of
     * guessing.
     */
    static String pickAbsoluteSeek(List<SeekCandidate> candidates) {
        if (candidates == null) return null;
        String absolute = null;
        for (SeekCandidate candidate : candidates) {
            if (candidate == null || candidate.readsPosition) continue;
            if (absolute != null) return null;
            absolute = candidate.name;
        }
        return absolute;
    }

    /**
     * Whether [value] is the story [item] held by a field of [fieldType]. Object-typed fields
     * are too generic to trust, and only the same instance counts.
     */
    static boolean sameStoryItem(Class<?> fieldType, Object value, Object item) {
        return item != null && fieldType != null && fieldType != Object.class
                && fieldType.isInstance(item) && value == item;
    }

    // --- Hook installation -----------------------------------------------------

    public void install(DexKitBridge bridge) {
        try {
            ClassLoader cl = Module.hostClassLoader;
            Class<?> fragment = Class.forName(FRAGMENT, false, cl);
            Class<?> reelItem = Class.forName("com.instagram.model.reels.ReelItem", false, cl);

            List<MethodData> found = DexKitQueryCache.findMethod(bridge, FindMethod.create().matcher(
                    MethodMatcher.create()
                            .declaredClass(FRAGMENT).returnType("void")
                            .paramTypes("com.instagram.model.reels.ReelItem")
                            .usingStrings("end_scene", "comment")));
            if (found.isEmpty()) {
                // Newer builds moved the "end_scene" branch into a helper, leaving the
                // completion handler with "comment" and the photo timer.
                found = DexKitQueryCache.findMethod(bridge, FindMethod.create().matcher(
                        MethodMatcher.create()
                                .declaredClass(FRAGMENT).returnType("void")
                                .paramTypes("com.instagram.model.reels.ReelItem")
                                .usingStrings("comment")
                                .addUsingField(FieldMatcher.create()
                                        .declaredClass(FRAGMENT).name("photoTimerController"))));
                if (found.size() == 1) {
                    ModuleLog.line(TAG + "completion found without end_scene (photo timer + comment)");
                }
            }
            if (found.size() != 1) {
                ModuleLog.line(TAG + "❌ expected 1 story completion method, found " + found.size());
                if (enabled()) FeatureStatusTracker.setBroken(FEATURE, "story completion method not found");
                return;
            }
            MethodData completionData = found.get(0);
            Method completion = completionData.getMethodInstance(cl);

            Method replayCheck = null;
            int candidates = 0;
            for (MethodData invoke : completionData.getInvokes()) {
                if (!FRAGMENT.equals(invoke.getDeclaredClassName()) || !invoke.isMethod()) continue;
                Method method;
                try {
                    method = invoke.getMethodInstance(cl);
                } catch (Throwable ignored) {
                    continue;
                }
                if (Modifier.isStatic(method.getModifiers()) || method.getReturnType() != boolean.class) continue;
                Class<?>[] params = method.getParameterTypes();
                if (params.length != 1 || params[0] != reelItem || !Modifier.isPrivate(method.getModifiers())) continue;
                if (replayCheck != null && replayCheck.equals(method)) continue;
                replayCheck = method;
                candidates++;
            }
            if (candidates != 1) {
                ModuleLog.line(TAG + "❌ expected 1 replay check in " + completion.getName() + ", found " + candidates);
                if (enabled()) FeatureStatusTracker.setBroken(FEATURE, "replay check not unique");
                return;
            }

            resolveVideoPlayer(bridge, fragment);

            XposedBridge.hookMethod(completion, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    JitGuard.tick(param.method);
                    int depth = ++IN_COMPLETION.get()[0];
                    if (depth == 1) FORCED.get()[0] = false;
                }

                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    int depth = --IN_COMPLETION.get()[0];
                    if (depth != 0 || !FORCED.get()[0]) return;
                    FORCED.get()[0] = false;
                    restartVideo(param.thisObject, param.args[0]);
                }
            });
            XposedBridge.hookMethod(replayCheck, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    JitGuard.tick(param.method);
                    if (!shouldForce(enabled(), IN_COMPLETION.get()[0])) return;
                    FORCED.get()[0] = true;
                    param.setResult(true);
                    if (RUNTIME_LOGGED.compareAndSet(false, true)) {
                        FeatureStatusTracker.setRuntimeObserved(FEATURE);
                        ModuleLog.line(TAG + "✅ story loop active");
                    }
                }
            });
            XposedBridge.deoptimizeMethod(completion); // keep the replay check a real call
            ModuleLog.line(TAG + "✅ Hooked " + completion.getName() + " / " + replayCheck.getName()
                    + (seekToMethod != null ? " (video seek " + seekToMethod.getName() + ")" : " (photos only)"));
            FeatureStatusTracker.setHooked(FEATURE);
        } catch (Throwable t) {
            ModuleLog.line(TAG + "❌ " + t);
            if (enabled()) FeatureStatusTracker.setBroken(FEATURE, String.valueOf(t));
        }
    }

    private static void resolveVideoPlayer(DexKitBridge bridge, Class<?> fragment) {
        playerField = null;
        seekToMethod = null;
        resumeMethod = null;
        try {
            Field field;
            try {
                field = fragment.getDeclaredField("mVideoPlayer");
            } catch (NoSuchFieldException e) {
                return;
            }
            Class<?> api = field.getType();
            if (!api.isInterface()) return;

            List<Method> seeks = new ArrayList<>();
            Method resume = null;
            for (Method method : api.getMethods()) {
                Class<?>[] params = method.getParameterTypes();
                if (method.getReturnType() == void.class && params.length == 1 && params[0] == int.class) {
                    seeks.add(method);
                } else if (method.getReturnType() == void.class && params.length == 2
                        && params[0] == String.class && params[1] == boolean.class) {
                    if (resume != null) return; // ambiguous: don't guess
                    resume = method;
                }
            }
            if (seeks.size() != 2 || resume == null) return;

            List<ClassData> impls = DexKitQueryCache.findClass(bridge, FindClass.create().matcher(
                    ClassMatcher.create().addInterface(api.getName())));
            String absolute = null;
            for (ClassData impl : impls) {
                List<SeekCandidate> probes = new ArrayList<>();
                boolean skipImpl = false;
                for (Method seek : seeks) {
                    List<MethodData> data = DexKitQueryCache.findMethod(bridge, FindMethod.create().matcher(
                            MethodMatcher.create().declaredClass(impl.getName())
                                    .name(seek.getName()).paramTypes("int").returnType("void")));
                    if (data.size() != 1) {
                        skipImpl = true;
                        break;
                    }
                    boolean readsPosition = false;
                    for (MethodData invoke : data.get(0).getInvokes()) {
                        if (invoke.isMethod() && "int".equals(invoke.getReturnTypeName())
                                && invoke.getParamTypeNames().isEmpty()) {
                            readsPosition = true;
                            break;
                        }
                    }
                    probes.add(new SeekCandidate(seek.getName(), readsPosition));
                }
                if (skipImpl) continue;
                String picked = pickAbsoluteSeek(probes);
                if (picked == null) continue;
                if (absolute != null && !absolute.equals(picked)) return; // conflicting: don't guess
                absolute = picked;
            }
            if (absolute == null) return;

            field.setAccessible(true);
            playerField = field;
            seekToMethod = api.getMethod(absolute, int.class);
            resumeMethod = resume;
        } catch (Throwable t) {
            playerField = null;
            seekToMethod = null;
            resumeMethod = null;
            ModuleLog.line(TAG + "⚠️ video rewind unavailable: " + t);
        }
    }

    private static void restartVideo(Object fragment, Object item) {
        Field field = playerField;
        Method seek = seekToMethod;
        Method resume = resumeMethod;
        if (field == null || seek == null || resume == null || item == null) return;
        try {
            Object player = field.get(fragment);
            if (player == null || !sameItem(player, item)) return;
            seek.invoke(player, 0);
            resume.invoke(player, "resume", false);
        } catch (Throwable t) {
            // Some players refuse to seek certain items (live/ad); the photo path still ran.
            ModuleLog.line(TAG + "⚠️ video rewind failed: " + (t.getCause() != null ? t.getCause() : t));
        }
    }

    /** The player holds its current item in a ReelItem field (see {@link #sameStoryItem}). */
    private static boolean sameItem(Object player, Object item) {
        for (Class<?> c = player.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) continue;
                try {
                    field.setAccessible(true);
                    if (sameStoryItem(field.getType(), field.get(player), item)) return true;
                } catch (Throwable ignored) {
                    // inaccessible field: try the next one
                }
            }
        }
        return false;
    }
}
