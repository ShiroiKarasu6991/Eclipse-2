package io.github.somilkhan.instaeclipse2.mods.ghost;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Parcelable;

import org.luckypray.dexkit.DexKitBridge;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import org.luckypray.dexkit.result.MethodData;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import io.github.somilkhan.instaeclipse2.utils.core.DexKitCache;
import io.github.somilkhan.instaeclipse2.utils.core.DexKitQueryCache;
import io.github.somilkhan.instaeclipse2.utils.core.JitGuard;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker;
import io.github.somilkhan.instaeclipse2.utils.log.ModuleLog;
import io.github.somilkhan.instaeclipse2.xposedcompat.AndroidAppHelper;
import io.github.somilkhan.instaeclipse2.xposedcompat.XC_MethodHook;
import io.github.somilkhan.instaeclipse2.xposedcompat.XposedBridge;

/**
 * Call blocker: incoming Instagram calls can be kept quiet (Ghost / Direct area).
 *
 * <p>Instagram turns an incoming call into its ring and full-screen screen in one method: the
 * ring activity intent is built there, with the call object as a parameter. The hook asks
 * {@link #drop} first with that object; a yes returns before Instagram rings, so the phone stays
 * quiet. With decline on, the call is also declined through the same service the Decline button
 * on Instagram's call notification starts, so the caller is told instead of hearing it ring out.
 *
 * <p>The call object is an Instagram data class and only its text is read. A ringing call is
 * recognised by its {@code RtcCallConnectionEntity(state=Incoming,} prefix; ended calls, live
 * invites and calls moved from another device have other states and go through, so a ring that
 * did start always clears.
 *
 * <p>Fails open: anything unexpected lets the call ring, and a ringing call whose caller can't be
 * read also rings, since a list that can't name the caller must never silence people you wanted to
 * hear. A decline Android refuses is simply retried on the next ring of the same call.
 */
public final class CallBlockerHook {

    private static final String TAG = "(Eclipse2|CallBlocker) ";
    private static final String CACHE = "CallBlocker_ring";

    /** The action of the intent an incoming call opens its screen with, loaded only by the ring. */
    static final String INCOMING_CALL_ACTION = "rtc_call_activity_intent_action_incoming_call";

    /** How the text of a ringing call starts, and the class name that says it's a call at all. */
    static final String CALL_CLASS = "RtcCallConnectionEntity";
    static final String RINGING = CALL_CLASS + "(state=Incoming,";

    /** Markers in the call text: who is calling, and what tells two calls apart. */
    static final String CALLER_ID = ", callerId=";
    static final String CALLER_NAME = ", callerName=";
    static final String AFTER_NAME = ", displayUri=";
    static final String CALL_KEY = ", callKey=";

    /** The service behind the Decline button on Instagram's call notification, and what it reads. */
    static final String DECLINE_SERVICE = "com.instagram.rtc.signaling.notifications.service.RtcCallActionIntentHandlerService";
    static final String DECLINE_ACTION = "DECLINE";
    static final String CALL_EXTRA = "com.instagram.rtc.notifications.service.entity";

    /** How long a call already declined isn't declined again, when Instagram rings it twice. */
    static final long SAME_CALL_MS = 60_000L;

    /** The calls declined lately, by {@link #callKey}, with when. */
    private static final Map<String, Long> DECLINED_AT = new HashMap<>();

    private static volatile boolean loggedBlock;

    private CallBlockerHook() {}

    /** Who can ring the phone with a call. */
    public enum Mode {
        EVERYONE,
        NOBODY,
        ONLY_LIST,
        EXCEPT_LIST;

        /** Whether this choice reads the list of people. */
        boolean usesList() {
            return this == ONLY_LIST || this == EXCEPT_LIST;
        }
    }

    /**
     * Wiring point for the settings task: replace the body with
     * {@code return FeatureFlags.callBlocker;}. Until then the installed hook never changes a
     * call, so no setting or UI is needed yet.
     */
    static boolean featureFlagValue() {
        return false;
    }

    /**
     * Wiring point: the stored mode. NOBODY until a mode setting exists, so a plain on/off switch
     * blocks every incoming call.
     */
    static Mode mode() {
        return Mode.NOBODY;
    }

    /**
     * Wiring point: the accounts for {@link Mode#ONLY_LIST} / {@link Mode#EXCEPT_LIST}, separated
     * by newlines or commas (usernames or numeric ids).
     */
    static String listedAccounts() {
        return "";
    }

    /** Wiring point: also send Instagram's own Decline for a call that doesn't ring. */
    static boolean declineBlockedCalls() {
        return false;
    }

    public static void install(DexKitBridge bridge, ClassLoader cl) {
        try {
            // Cold-sweep gate: with the feature off, do not pay its DexKit queries on the
            // expensive first sweep. A warm cache installs cheaply (descriptor lookup), so the
            // hook is present for a live toggle.
            if (!featureFlagValue() && !DexKitCache.isCacheValid()) return;

            List<Method> rings = DexKitCache.isCacheValid() ? DexKitCache.loadMethods(CACHE, cl) : null;
            if (rings == null || rings.isEmpty()) {
                rings = new ArrayList<>();
                for (MethodData data : DexKitQueryCache.findMethod(bridge, FindMethod.create()
                        .matcher(MethodMatcher.create().usingStrings(INCOMING_CALL_ACTION)))) {
                    try {
                        Method method = data.getMethodInstance(cl);
                        if (method.getReturnType() == void.class && callIndex(method) >= 0) rings.add(method);
                    } catch (Throwable ignored) {}
                }
                if (rings.isEmpty()) {
                    ModuleLog.line(TAG + "❌ incoming-call ring method not found");
                    return;
                }
                DexKitCache.saveMethods(CACHE, rings);
            }

            int hooked = 0;
            for (Method ring : rings) {
                final int call = callIndex(ring);
                if (call < 0) continue;
                XposedBridge.hookMethod(ring, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        JitGuard.tick(param.method);
                        if (!featureFlagValue()) return;
                        if (call >= param.args.length) return;
                        if (drop(param.args[call])) param.setResult(null);
                    }
                });
                hooked++;
            }
            if (hooked > 0) FeatureStatusTracker.setHooked("CallBlocker");
            ModuleLog.line(TAG + (hooked > 0 ? "✅ hooked " : "❌ could not hook ")
                    + hooked + "/" + rings.size() + " incoming-call method(s)");
        } catch (Throwable failure) {
            ModuleLog.line(TAG + "❌ " + failure);
        }
    }

    /** Index of the call object among a method's parameters, or -1 when it takes none. */
    static int callIndex(Method method) {
        Class<?>[] parameters = method.getParameterTypes();
        for (int i = 0; i < parameters.length; i++) {
            if (parameters[i].getName().endsWith("RtcConnectionEntity")) return i;
        }
        return -1;
    }

    /** Asked first with a call Instagram is about to ring. True means it doesn't ring. Never throws. */
    static boolean drop(Object call) {
        try {
            if (!featureFlagValue() || call == null) return false;
            String text = String.valueOf(call);
            if (!ringing(text)) return false;
            Mode mode = mode();
            List<String> list = mode != null && mode.usesList() ? accounts(listedAccounts()) : new ArrayList<>();
            if (mode == null || !drops(mode, text, list)) return false;
            if (!loggedBlock) {
                loggedBlock = true;
                ModuleLog.line(TAG + "incoming call kept quiet");
            }
            FeatureStatusTracker.setRuntimeObserved("CallBlocker");
            if (declineBlockedCalls()) {
                decline(AndroidAppHelper.currentApplication(), call, text, System.currentTimeMillis());
            }
            return true;
        } catch (Throwable failure) {
            ModuleLog.line(TAG + "⚠️ call left ringing: " + failure);
            return false;
        }
    }

    /** Whether the call text says a call is ringing to you right now. */
    static boolean ringing(String text) {
        return text != null && text.startsWith(RINGING);
    }

    /**
     * Whether a ringing call with this text stays quiet. A caller the list can't be checked
     * against rings, and so does an unknown mode.
     */
    static boolean drops(Mode mode, String text, List<String> list) {
        if (mode == null || mode == Mode.EVERYONE) return false;
        if (mode == Mode.NOBODY) return true;
        String name = normalize(between(text, CALLER_NAME, AFTER_NAME));
        String id = normalize(between(text, CALLER_ID, ", "));
        if (name == null && id == null) return false;
        boolean listed = (name != null && list.contains(name)) || (id != null && list.contains(id));
        return mode == Mode.ONLY_LIST ? !listed : listed;
    }

    /** What sits between two markers in the text, or null when it's missing, empty or "null". */
    static String between(String text, String start, String end) {
        if (text == null) return null;
        int from = text.indexOf(start);
        if (from < 0) return null;
        from += start.length();
        int to = text.indexOf(end, from);
        if (to <= from) return null;
        String value = text.substring(from, to).trim();
        return value.isEmpty() || "null".equals(value) ? null : value;
    }

    /** A list entry: no surrounding space, no leading @, lower case; null when nothing is left. */
    static String normalize(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        while (trimmed.startsWith("@")) trimmed = trimmed.substring(1).trim();
        return trimmed.isEmpty() ? null : trimmed.toLowerCase(Locale.ROOT);
    }

    /** The list setting as normalized entries, duplicates dropped. */
    static List<String> accounts(String value) {
        List<String> out = new ArrayList<>();
        if (value == null) return out;
        for (String part : value.split("[,\\n\\r]+")) {
            String entry = normalize(part);
            if (entry != null && !out.contains(entry)) out.add(entry);
        }
        return out;
    }

    /** What tells one call from another in its text: its call key, or the whole text without one. */
    static String callKey(String text) {
        if (text == null) return null;
        int at = text.indexOf(CALL_KEY);
        return at < 0 ? text : text.substring(at);
    }

    /** Takes the one decline for a call key within {@link #SAME_CALL_MS}; false when taken lately. */
    static boolean claimDecline(String key, long now) {
        synchronized (DECLINED_AT) {
            for (Iterator<Long> at = DECLINED_AT.values().iterator(); at.hasNext(); ) {
                if (now - at.next() >= SAME_CALL_MS) at.remove();
            }
            if (DECLINED_AT.containsKey(key)) return false;
            DECLINED_AT.put(key, now);
            return true;
        }
    }

    /** Gives a claim back when the decline did not start, so a later ring tries again. */
    static void releaseDecline(String key) {
        synchronized (DECLINED_AT) {
            DECLINED_AT.remove(key);
        }
    }

    /** Forgets the calls declined lately, as a new process would. */
    static void forgetDeclines() {
        synchronized (DECLINED_AT) {
            DECLINED_AT.clear();
        }
    }

    /**
     * Declines a call that doesn't ring through the service behind Instagram's call
     * notification Decline button. Once per call within {@link #SAME_CALL_MS}; never throws.
     */
    static void decline(Context context, Object call, String text, long now) {
        if (context == null || !(call instanceof Parcelable)) return;
        String key = callKey(text);
        if (!claimDecline(key, now)) return;
        boolean started = false;
        try {
            Bundle extras = new Bundle();
            extras.putParcelable(CALL_EXTRA, (Parcelable) call);
            Intent intent = new Intent(DECLINE_ACTION)
                    .setClassName(context.getPackageName(), DECLINE_SERVICE)
                    .putExtras(extras);
            started = context.startService(intent) != null;
        } catch (IllegalStateException | SecurityException refused) {
            // Android refuses a service started from the background outside the moments it allows.
        } catch (Throwable failure) {
            ModuleLog.line(TAG + "⚠️ decline failed: " + failure);
        }
        if (!started) releaseDecline(key);
    }
}
