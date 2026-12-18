package io.github.somilkhan.instaeclipse2.mods.misc;

import org.luckypray.dexkit.DexKitBridge;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import org.luckypray.dexkit.result.MethodData;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import io.github.somilkhan.instaeclipse2.Xposed.Module;
import io.github.somilkhan.instaeclipse2.compat.XC_MethodHook;
import io.github.somilkhan.instaeclipse2.compat.XposedBridge;
import io.github.somilkhan.instaeclipse2.utils.core.IgModels;
import io.github.somilkhan.instaeclipse2.utils.core.JitGuard;
import io.github.somilkhan.instaeclipse2.utils.core.SafeReflect;
import io.github.somilkhan.instaeclipse2.utils.core.StringTables;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker;
import io.github.somilkhan.instaeclipse2.utils.log.ModuleLog;
import io.github.somilkhan.instaeclipse2.utils.users.UserUtils;

/**
 * Story tray priority and order: stable-sorts the reel list Home's story tray gets from the reel
 * store, so the accounts you list come first (in your order) while they have a story you haven't
 * watched, then the rest of the unwatched stories in Instagram's order, then the watched ones.
 *
 * <p>Instagram's tray is a list of reels with mixed entries: ordinary accounts' stories, your own
 * story, ads, suggested accounts, highlights and other cards. Only ordinary story entries take
 * part in the sort. Every other entry keeps the slot Instagram gave it, so nothing is added,
 * dropped or moved elsewhere in the row.
 *
 * <p>The sort is stable: two entries with the same rank keep the order the store handed them in.
 * A watched entry of a listed account is not pulled forward: the priority list only lifts stories
 * still unwatched, and later puts the entry back at its place when a new story arrives.
 *
 * <p>Enabled at runtime (hot toggle): the hook is always installed and the callback reads
 * {@link #enabled()}. This class is self-contained; the settings wiring is a separate task (see
 * {@link #featureFlagValue()} and {@link #priorityAccountsValue()}).
 */
public final class StoryTrayOrderHook {

    private static final String TAG = "(Eclipse2 | StoryTrayOrder): ";
    private static final String FEATURE = "StoryTrayOrder";

    /** The store's method for Home's top row logs this when it has no reels: it names the store class. */
    private static final String MAIN_TRAY_EMPTY = "main feed tray reels is empty";
    private static final String SESSION = "com.instagram.common.session.UserSession";

    /** The native reel kind of an ordinary account's story. Every other kind keeps its slot. */
    private static final String USER_REEL = "USER_REEL";

    /** A reel the sort leaves alone: a special entry or your own story keeps its slot. */
    static final int PINNED = -1;
    /** An ordinary story the account hasn't watched yet. */
    static final int UNSEEN = 0;
    /** An ordinary story the account has watched. */
    static final int WATCHED = 1;

    /** How one reel reads: its watch state. {@link #PINNED}, {@link #UNSEEN} or {@link #WATCHED}. */
    interface Seen {
        int state(Object reel);
    }

    /** The account a reel belongs to, or null when it can't be read. */
    interface Name {
        String account(Object reel);
    }

    // --- Settings wiring point -------------------------------------------------
    /** Current value of the Story tray priority/order switch. */
    static boolean featureFlagValue() {
        return FeatureFlags.storyTrayOrder;
    }

    /** The user's priority list as stored (one account per line, a comma works too). */
    static String priorityAccountsValue() {
        return FeatureFlags.storyTrayPriorityAccounts;
    }

    /** Whether the user turned Story tray order on. */
    static boolean enabled() {
        return featureFlagValue();
    }

    /** The priority list, first account first. */
    static List<String> priorityAccounts() {
        return accounts(priorityAccountsValue());
    }

    // --- Pure ordering (unit-tested) -------------------------------------------

    /**
     * The accounts in a stored list: one per line (a comma works too), each trimmed of spaces and a
     * leading at sign, lower case, the empty ones and repeats left out, the first line first.
     */
    static List<String> accounts(String stored) {
        if (stored == null || stored.trim().isEmpty()) return Collections.emptyList();
        List<String> names = new ArrayList<>();
        for (String piece : stored.split("[,\\n\\r]")) {
            String name = normalize(piece);
            if (name != null && !names.contains(name)) names.add(name);
        }
        return Collections.unmodifiableList(names);
    }

    /** A username as the list holds it, or null when nothing is left of it. */
    static String normalize(String name) {
        if (name == null) return null;
        String trimmed = name.trim();
        while (trimmed.startsWith("@")) trimmed = trimmed.substring(1).trim();
        return trimmed.isEmpty() ? null : trimmed.toLowerCase(Locale.ROOT);
    }

    /**
     * The tray's [reels] in the order to show: priority accounts first (in list order), then the
     * remaining unwatched stories, then the watched ones, by a stable sort. Entries that read
     * {@link #PINNED} keep their slots. Returns [reels] itself unless the tray needs reordering,
     * and never mutates it.
     */
    static List<Object> order(List<Object> reels, boolean enabled, List<String> priority,
                              Seen seen, Name name) {
        if (!enabled || reels == null || reels.size() < 2) return reels;
        List<String> wanted = priority == null ? Collections.emptyList() : priority;

        List<Object> ordinary = new ArrayList<>(reels.size());
        List<Integer> slots = new ArrayList<>(reels.size());
        List<Integer> ranks = new ArrayList<>(reels.size());
        for (int index = 0; index < reels.size(); index++) {
            Object reel = reels.get(index);
            if (reel == null) continue;
            int state = seen.state(reel);
            if (state != UNSEEN && state != WATCHED) continue; // pinned: keep its slot
            int rank;
            if (state == WATCHED) {
                rank = wanted.size() + 1;
            } else {
                String account = normalize(name.account(reel));
                int place = account == null ? -1 : wanted.indexOf(account);
                rank = place >= 0 ? place : wanted.size();
            }
            slots.add(index);
            ordinary.add(reel);
            ranks.add(rank);
        }
        if (ordinary.size() < 2) return reels;

        List<Integer> sequence = new ArrayList<>(ordinary.size());
        for (int at = 0; at < ordinary.size(); at++) sequence.add(at);
        // Stable by contract: equal ranks keep the order the store handed them in.
        sequence.sort(Comparator.comparingInt(ranks::get));

        boolean changed = false;
        for (int at = 0; at < ordinary.size() && !changed; at++) {
            changed = reels.get(slots.get(at)) != ordinary.get(sequence.get(at));
        }
        if (!changed) return reels;

        List<Object> ordered = new ArrayList<>(reels);
        for (int at = 0; at < ordinary.size(); at++) {
            ordered.set(slots.get(at), ordinary.get(sequence.get(at)));
        }
        return ordered;
    }

    // --- Hook installation -----------------------------------------------------

    /** Reads the tray's reels through the store and the Reel model. */
    private static final class StoreReader implements Seen, Name {
        private final Object store;

        StoreReader(Object store) {
            this.store = store;
        }

        @Override
        public int state(Object reel) {
            return seenState(store, reel);
        }

        @Override
        public String account(Object reel) {
            return accountName(reel);
        }
    }

    /**
     * Hooks the reel store's tray listers. Called from Module's patch sweep; safe to call once.
     * Every lookup is fail-safe: when the store or a shape isn't found exactly, the hook stays
     * inert instead of guessing.
     */
    public void install(DexKitBridge bridge) {
        try {
            ClassLoader cl = Module.hostClassLoader;
            IgModels.ensure(bridge, cl);
            List<MethodData> hits = StringTables.findMethodUsingStrings(bridge,
                    matcher -> matcher.returnType("java.util.List").paramTypes("boolean", "boolean"),
                    MAIN_TRAY_EMPTY);
            String storeName = null;
            for (MethodData hit : hits) {
                if (!hit.isMethod() || !loads(hit.getClassName(), cl)) continue;
                if (storeName != null && !storeName.equals(hit.getClassName())) {
                    storeName = null; // two stores: don't guess
                    break;
                }
                storeName = hit.getClassName();
            }
            if (storeName == null) {
                ModuleLog.line(TAG + "❌ reel store not found (" + MAIN_TRAY_EMPTY + ")");
                return;
            }
            Class<?> store = Class.forName(storeName, false, cl);

            XC_MethodHook hook = new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    JitGuard.tick(param.method);
                    if (!enabled()) return;
                    try {
                        Object result = param.getResult();
                        if (!(result instanceof List<?>)) return;
                        @SuppressWarnings("unchecked")
                        List<Object> reels = (List<Object>) result;
                        StoreReader reader = new StoreReader(param.thisObject);
                        List<Object> ordered = order(reels, true, priorityAccounts(), reader, reader);
                        List<String> names = new ArrayList<>();
                        for (Object reel : reels) names.add(String.valueOf(reader.account(reel)));
                        List<String> after = new ArrayList<>();
                        for (Object reel : ordered) after.add(String.valueOf(reader.account(reel)));
                        ModuleLog.line(TAG + "tray order priority=" + priorityAccounts()
                                + " changed=" + (ordered != reels) + " before=" + names + " after=" + after);
                        if (ordered != reels) param.setResult(ordered);
                    } catch (Throwable t) {
                        // Fail open: the tray keeps Instagram's order.
                        ModuleLog.line(TAG + "⚠️ tray order failed open: " + t);
                    }
                }
            };

            List<Method> topRow = new ArrayList<>();
            List<Method> feedAdapter = new ArrayList<>();
            for (Method method : SafeReflect.methods(store)) {
                int modifiers = method.getModifiers();
                if (Modifier.isStatic(modifiers) || !Modifier.isPublic(modifiers)
                        || !Modifier.isSynchronized(modifiers)) continue;
                if (!List.class.isAssignableFrom(method.getReturnType())) continue;
                Class<?>[] params = method.getParameterTypes();
                if (params.length == 2 && params[0] == boolean.class && params[1] == boolean.class) {
                    topRow.add(method);
                } else if (params.length == 1 && params[0] == List.class) {
                    feedAdapter.add(method);
                }
            }
            if (topRow.isEmpty()) {
                ModuleLog.line(TAG + "❌ top-row lister not found on " + storeName);
                return;
            }
            int hooked = 0;
            for (Method method : topRow) {
                XposedBridge.hookMethod(method, hook);
                hooked++;
            }
            // Home's feed adapter reads the tray through exactly one (List)List lister; with more
            // than one the shape is no longer sure, so that entry is left unhooked rather than
            // reordering a list that may not be the tray.
            if (feedAdapter.size() == 1) {
                XposedBridge.hookMethod(feedAdapter.get(0), hook);
                hooked++;
            } else if (!feedAdapter.isEmpty()) {
                ModuleLog.line(TAG + "⚠️ feed-adapter lister ambiguous (" + feedAdapter.size()
                        + " candidates), left unhooked");
            }
            FeatureStatusTracker.setHooked(FEATURE);
            ModuleLog.line(TAG + "✅ reel store " + storeName + ": hooked " + hooked + " tray lister(s)");
            FeatureStatusTracker.setHooked("StoryTrayOrder");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "❌ " + t);
        }
    }

    private static boolean loads(String className, ClassLoader cl) {
        try {
            Class.forName(className, false, cl);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    // --- Reading a reel (fail-safe: anything unreadable is pinned) ---------------

    /** The Reel model's members, resolved once for the class the tray actually holds. */
    private static final class ReelShape {
        final Class<?> type;
        final Field kind;
        final Method owner;
        final Method seenCheck;

        ReelShape(Class<?> type, Field kind, Method owner, Method seenCheck) {
            this.type = type;
            this.kind = kind;
            this.owner = owner;
            this.seenCheck = seenCheck;
        }
    }

    private static volatile ReelShape reelShape;

    private static ReelShape reelShape(Class<?> type) {
        ReelShape shape = reelShape;
        if (shape != null && shape.type == type) return shape;
        shape = resolveReelShape(type);
        reelShape = shape;
        return shape;
    }

    /**
     * The reel's kind field, owner getter and "seen?" check, each only when exactly one candidate
     * has the shape. Anything ambiguous stays null and the reel is pinned.
     */
    private static ReelShape resolveReelShape(Class<?> type) {
        Field kind = null;
        int kinds = 0;
        for (Field field : SafeReflect.fields(type)) {
            if (Modifier.isStatic(field.getModifiers()) || !Enum.class.isAssignableFrom(field.getType())) continue;
            if (!hasConstant(field.getType(), USER_REEL)) continue;
            kind = field;
            kinds++;
        }
        if (kinds == 1) {
            kind.setAccessible(true);
        } else {
            kind = null;
        }

        Method owner = null;
        int owners = 0;
        Method seen = null;
        int checks = 0;
        for (Method method : SafeReflect.publicMethods(type)) {
            if (Modifier.isStatic(method.getModifiers()) || method.isBridge() || method.isSynthetic()) continue;
            Class<?>[] params = method.getParameterTypes();
            if (params.length == 0) {
                String returns = method.getReturnType().getName();
                if (returns.equals(IgModels.userClassName()) || returns.equals(IgModels.LEGACY_USER)) {
                    owner = method;
                    owners++;
                }
            } else if (params.length == 1 && params[0].getName().equals(SESSION)
                    && method.getReturnType() == boolean.class) {
                seen = method;
                checks++;
            }
        }
        return new ReelShape(type,
                kind,
                owners == 1 ? owner : null,
                checks == 1 ? seen : null);
    }

    /** Whether the enum [type] has a constant named [name], without initialising it. */
    private static boolean hasConstant(Class<?> type, String name) {
        for (Field field : SafeReflect.fields(type)) {
            if (field.isEnumConstant() && field.getName().equals(name)) return true;
        }
        return false;
    }

    /**
     * The watch state of [reel] in the tray of [store]: {@link #PINNED} for a special entry, the
     * signed-in account's own story, or anything that can't be read; else {@link #UNSEEN} or
     * {@link #WATCHED} from Instagram's own check.
     */
    static int seenState(Object store, Object reel) {
        try {
            ReelShape shape = reelShape(reel.getClass());
            if (shape.kind == null || shape.owner == null || shape.seenCheck == null) return PINNED;
            Object kind = shape.kind.get(reel);
            if (!(kind instanceof Enum<?>) || !USER_REEL.equals(((Enum<?>) kind).name())) return PINNED;
            Object owner = shape.owner.invoke(reel);
            if (owner == null || isOwn(store, owner)) return PINNED;
            Object session = session(store);
            if (session == null) return PINNED;
            return Boolean.TRUE.equals(shape.seenCheck.invoke(reel, session)) ? WATCHED : UNSEEN;
        } catch (Throwable ignored) {
            return PINNED; // Instagram's slot stays
        }
    }

    /** The account a [reel] belongs to, or null. */
    static String accountName(Object reel) {
        try {
            ReelShape shape = reelShape(reel.getClass());
            if (shape.owner == null) return null;
            Object owner = shape.owner.invoke(reel);
            return owner == null ? null : UserUtils.callUsernameGetter(owner);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** Whether [owner] is the signed-in account: its id against the session's, when both read. */
    private static boolean isOwn(Object store, Object owner) {
        Object session = session(store);
        String ownerId = userId(owner);
        String sessionId = callString(session, "getUserId");
        return ownerId != null && sessionId != null && ownerId.equals(sessionId);
    }

    private static String userId(Object user) {
        String id = IgModels.readString(user, "pk");
        if (id == null) id = IgModels.readString(user, "id");
        if (id == null) id = callString(user, "getId");
        return id == null || id.isEmpty() ? null : id;
    }

    private static String callString(Object target, String methodName) {
        if (target == null) return null;
        try {
            Method method = target.getClass().getMethod(methodName);
            Object value = method.invoke(target);
            return value instanceof String string && !string.isEmpty() ? string : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** The UserSession field of a store, resolved once per store class. */
    private static final class StoreAccess {
        final Class<?> type;
        final Field session;

        StoreAccess(Class<?> type, Field session) {
            this.type = type;
            this.session = session;
        }
    }

    private static volatile StoreAccess storeAccess;

    private static Object session(Object store) {
        if (store == null) return null;
        StoreAccess access = storeAccess;
        if (access == null || access.type != store.getClass()) {
            Field found = null;
            int count = 0;
            for (Class<?> type = store.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
                for (Field field : SafeReflect.fields(type)) {
                    if (Modifier.isStatic(field.getModifiers())) continue;
                    if (!field.getType().getName().equals(SESSION)) continue;
                    found = field;
                    count++;
                }
            }
            if (count == 1) found.setAccessible(true);
            access = new StoreAccess(store.getClass(), count == 1 ? found : null);
            storeAccess = access;
        }
        try {
            return access.session == null ? null : access.session.get(store);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
