package io.github.somilkhan.instaeclipse2.mods.feed;
import io.github.somilkhan.instaeclipse2.utils.core.DexKitQueryCache;

import org.luckypray.dexkit.DexKitBridge;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import org.luckypray.dexkit.result.MethodData;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import io.github.somilkhan.instaeclipse2.compat.XC_MethodHook;
import io.github.somilkhan.instaeclipse2.compat.XposedBridge;
import io.github.somilkhan.instaeclipse2.utils.core.DexKitCache;
import io.github.somilkhan.instaeclipse2.utils.core.StringTables;
import io.github.somilkhan.instaeclipse2.utils.core.IgModels;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker;
import io.github.somilkhan.instaeclipse2.utils.log.ModuleLog;

public class HideSuggestedFeedItemsHook {

    private static final String CACHE_KEY_PARSER = "FeedItemParserClass";
    private static final String CACHE_KEY_HAS_LIKED = "MediaHasLikedGetter";

    // Feed-item kind enum constant names of suggestion units: a single
    // suggested post ("EXPLORE_STORY", JSON "explore_story", whose Media is
    // nested one level down) and the suggested-account rows. Every name was
    // verified present in IG 457's feed-item kind enum (the enum class's
    // <clinit> pairs each JSON key with this constant name).
    // Threads kinds are deliberately absent — they keep their own flag and
    // slot check below — as are MEDIA / MIXED_UNCONNECTED and every other
    // kind.
    //
    // A kind match alone NEVER nulls a unit. EXPLORE_STORY is also the kind
    // of regular explore-feed units — a cold first page can be EXPLORE_STORY
    // throughout — so nulling on the kind alone emptied the whole feed (no
    // bound views, pagination never triggered, skeleton forever). A unit is
    // nulled only when the kind matches AND an inner positive marker is
    // present: the mark Instagram itself puts on the post
    // ({@link #suggestionMarker}) for EXPLORE_STORY, or kind + no Media at
    // all for the account rows.
    private static final Set<String> SUGGESTION_KINDS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "EXPLORE_STORY",
                    "SUGGESTED_USERS", "SUGGESTED_TOP_ACCOUNTS", "SUGGESTED_PRODUCERS",
                    "SUGGESTED_PRODUCERS_V2", "SUGGESTED_CLOSE_FRIENDS", "SUGGESTED_BUSINESSES",
                    "SUGGESTED_SHOPS", "SUGGESTED_HASHTAGS", "SUGGESTED_SHAREABLE_LISTS",
                    "FOLLOW_CHAIN_USERS", "TYA_SUGGESTIONS_IN_FEED_UNIT")));

    // The suggested-account rows of {@link #SUGGESTION_KINDS}: rows of
    // accounts/shops/hashtags carrying no post. The kind plus "no Media
    // direct or nested" positively identifies such a row (a post wrapper
    // always carries its Media one level down at most).
    private static final Set<String> ACCOUNT_SUGGESTION_KINDS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "SUGGESTED_USERS", "SUGGESTED_TOP_ACCOUNTS", "SUGGESTED_PRODUCERS",
                    "SUGGESTED_PRODUCERS_V2", "SUGGESTED_CLOSE_FRIENDS", "SUGGESTED_BUSINESSES",
                    "SUGGESTED_SHOPS", "SUGGESTED_HASHTAGS", "SUGGESTED_SHAREABLE_LISTS",
                    "FOLLOW_CHAIN_USERS", "TYA_SUGGESTIONS_IN_FEED_UNIT")));

    // inventory_source values Instagram counts as unconnected (a post put in
    // the feed from an account the viewer has no tie to). Every value was
    // verified present in IG 457's dex string table.
    private static final Set<String> UNCONNECTED_SOURCES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "mixed_unconnected", "recommended_in_feed_recs", "explore_story",
                    "explore_unconnected", "recommended_end_of_feed_recs")));

    // Bounded search for the unit's Media. IG 457 returns variant wrappers for
    // most units, and the Media is not always exactly one level below the
    // hooked result (a wrapper payload can hold another payload that holds the
    // post). The walk never enters Media/User, skips scalars and collections,
    // stops after MAX_MEDIA_SEARCH_NODES objects and MAX_MEDIA_SEARCH_DEPTH
    // levels, so a cyclic or very large object graph cannot hang the parser
    // hook. Missing the Media only weakens the predicate (it passes the unit
    // through), so a bounded miss is the safe answer.
    private static final int MAX_MEDIA_SEARCH_DEPTH = 3;
    private static final int MAX_MEDIA_SEARCH_NODES = 64;

    // Text markers of a suggested unit. Instagram labels the header of a
    // suggested post "Suggested for you" / "Suggested Photo by ..." and names
    // the unconnected origin in a source field. Captions can also start with
    // "Suggested", so a Media's own strings only count with the exact
    // accessibility shape ("Suggested Photo/Reel by ..."), never a bare
    // prefix; strings of the unit's other payload objects may be any
    // "Suggested ..." title. Long strings are ignored: a title is short, a
    // caption is not.
    private static final String SUGGESTED_MEDIA_PHOTO = "suggested photo by";
    private static final String SUGGESTED_MEDIA_REEL = "suggested reel by";
    private static final int MAX_SUGGESTED_TEXT_LENGTH = 96;

    // Safety valve (feed-empty guard), above every suggestion rule and always
    // on: after this many suggestion nulls in a row with no intervening
    // pass-through unit, the rest of the burst passes untouched for
    // VALVE_WINDOW_NANOS and a WARNING is logged. 8 sits above a plausible
    // legit streak of suggested posts inside a mixed page yet trips well
    // before a whole page is nulled, so a wrong predicate can never leave
    // the feed with no bound views to paginate from.
    private static final int MAX_CONSECUTIVE_SUGGESTION_NULLS = 8;
    private static final long VALVE_WINDOW_NANOS = 3_000_000_000L;
    private static final Object VALVE_LOCK = new Object();
    private static volatile long valveUntilNanos;
    private static int consecutiveSuggestionNulls;
    private static long suggestionNullCount;
    private static final Set<String> FIRST_HIT_LOGGED =
            Collections.newSetFromMap(new ConcurrentHashMap<>());

    // "has_liked" getter: Media.()Boolean on IG 447+, LiveTreeMediaDict.()Boolean on <= 446 (436)
    // — reached through the Media field of that type. Resolved once at install (#249).
    private static volatile Method hasLikedGetter;
    /** IG 458+: no typed getter; read "has_liked" through the model's generic accessor. */
    private static volatile Class<?> hashedMediaClass;

    /**
     * Per-result-class reflection shape, resolved once per class (2.11 cache).
     * {@code verifiedUnion} is the type guard (2.6) of the post/Threads/liked
     * rules: only the FeedItem union class declares both Media-typed slots and
     * Threads/TextApp-typed slots. On IG 457 the hooked parser returns variant
     * wrapper objects for most units, so unverified result types are only
     * touched by the suggestion rule, which requires positive evidence.
     * {@code allFields} caches every accessible declared field for the bounded
     * nested-Media search (suggestion and liked checks) and the text/marker
     * scan. {@code enumFields} caches the instance enum-typed slots (the item's
     * kind lives in one of them); a value whose constant name is in
     * {@link #SUGGESTION_KINDS} is only the first gate (see
     * {@link #suggestionEvidence}). The kind alone never nulls a unit; any
     * other value, a null slot or a reflection failure falls through to the
     * checks below untouched.
     */
    private static final class FeedItemShape {
        final boolean verifiedUnion;
        final Field[] mediaFields;
        final Field[] threadsFields;
        final Field[] allFields;
        final Field[] enumFields;

        FeedItemShape(boolean verifiedUnion, Field[] mediaFields, Field[] threadsFields,
                      Field[] allFields, Field[] enumFields) {
            this.verifiedUnion = verifiedUnion;
            this.mediaFields = mediaFields;
            this.threadsFields = threadsFields;
            this.allFields = allFields;
            this.enumFields = enumFields;
        }
    }

    private static final ConcurrentHashMap<Class<?>, FeedItemShape> SHAPES = new ConcurrentHashMap<>();

    private static FeedItemShape shapeFor(Class<?> clazz) {
        FeedItemShape shape = SHAPES.get(clazz);
        if (shape != null) return shape;
        shape = resolveShape(clazz);
        FeedItemShape prev = SHAPES.putIfAbsent(clazz, shape);
        return prev != null ? prev : shape;
    }

    private static FeedItemShape resolveShape(Class<?> clazz) {
        List<Field> mediaFields = new ArrayList<>();
        List<Field> threadsFields = new ArrayList<>();
        List<Field> allFields = new ArrayList<>();
        List<Field> enumFields = new ArrayList<>();
        for (Field f : clazz.getDeclaredFields()) {
            String typeName = f.getType().getSimpleName();
            boolean isMedia = typeName.equals("Media");
            // Instance enum slots only: the kind fields. Static enum slots
            // would be the constants of some other enum, never this item's kind.
            boolean isEnumKind = !Modifier.isStatic(f.getModifiers())
                    && Enum.class.isAssignableFrom(f.getType());
            // Threads-in-feed cross-promo unit types (ThreadsInFeedUnit...,
            // TextApp...UnitDictImpl, XDTTextApp...UnitDictImpl) — matched by
            // simple name since these are stable, unobfuscated GraphQL-generated
            // class names, unlike the surrounding obfuscated field names.
            boolean isThreadsUnit = typeName.contains("Threads")
                    || typeName.startsWith("TextApp") || typeName.startsWith("XDTTextApp");
            try {
                f.setAccessible(true);
            } catch (Throwable ignored) {
                continue;
            }
            allFields.add(f);
            if (isMedia) mediaFields.add(f);
            else if (isThreadsUnit) threadsFields.add(f);
            if (isEnumKind) enumFields.add(f);
        }
        boolean verifiedUnion = !mediaFields.isEmpty() && !threadsFields.isEmpty();
        return new FeedItemShape(verifiedUnion,
                mediaFields.toArray(new Field[0]), threadsFields.toArray(new Field[0]),
                allFields.toArray(new Field[0]), enumFields.toArray(new Field[0]));
    }

    /**
     * The name of the item's suggestion kind, or null: the first enum slot
     * whose constant name is in {@link #SUGGESTION_KINDS}, checked on the
     * hooked result first and then one level down in its wrapper payload.
     * This is only the gate — it never nulls a unit by itself (see the call
     * site and {@link #suggestionEvidence}). Null values, non-matching kinds
     * (MEDIA and the union's other enum slots included) and reflection
     * failures all answer null.
     */
    private static String suggestionKindName(Object result, FeedItemShape shape) {
        String direct = suggestionKindIn(result, shape);
        if (direct != null) return direct;
        // Wrapper-form units keep the FeedItem kind in a payload field rather
        // than on the hooked result itself. Reading it there lets the same
        // predicates apply to wrappers; a kind alone still never nulls.
        for (Field f : shape.allFields) {
            Object nested;
            try {
                nested = f.get(result);
            } catch (Throwable ignored) {
                continue;
            }
            if (!isWrapperNode(nested)) continue;
            String kind = suggestionKindIn(nested, shapeFor(nested.getClass()));
            if (kind != null) return kind;
        }
        return null;
    }

    private static String suggestionKindIn(Object target, FeedItemShape shape) {
        for (Field f : shape.enumFields) {
            try {
                Object value = f.get(target);
                if (value instanceof Enum<?> kind && SUGGESTION_KINDS.contains(kind.name())) {
                    return kind.name();
                }
            } catch (Throwable ignored) {}
        }
        return null;
    }

    /**
     * Instagram's own suggestion mark on a post, as a diagnostic string, or
     * null when the post carries no mark: its inventory_source naming an
     * unconnected source (a value in {@link #UNCONNECTED_SOURCES}, a
     * "recommended_" prefix or an "_unconnected" suffix), or its
     * is_ayf_media flag set. Both fields were verified on IG 457's Media
     * (typed getters reading exactly these field-name hashes). A post whose
     * values cannot be read (no accessor, unset field) answers null — the
     * caller then passes the unit through untouched (fail-safe).
     */
    private static String suggestionMarker(Object media) {
        if (media == null) return null;
        try {
            String source = IgModels.readString(media, "inventory_source");
            Boolean ayfMedia = IgModels.readBoolean(media, "is_ayf_media");
            return suggestionMarkerName(source, ayfMedia);
        } catch (Throwable ignored) {}
        return null;
    }

    /**
     * Pure marker decision: a source Instagram counts as unconnected (the
     * exact set, a "recommended_" prefix or an "_unconnected" suffix), else
     * the is_ayf_media flag. Null for anything else, unreadable values
     * included (fail-safe: the caller keeps the unit).
     */
    static String suggestionMarkerName(String source, Boolean ayfMedia) {
        String s = unconnectedSourceName(source);
        if (s != null) return "inventory_source=" + s;
        if (Boolean.TRUE.equals(ayfMedia)) return "is_ayf_media=true";
        return null;
    }

    private static boolean isValveActive() {
        return System.nanoTime() < valveUntilNanos;
    }

    private static void logFirstHit(String key, String message) {
        if (FIRST_HIT_LOGGED.add(key)) ModuleLog.line(message);
    }

    /** A unit the suggestion rule let through: the consecutive streak ends. */
    private static void noteSuggestionPass() {
        synchronized (VALVE_LOCK) {
            if (System.nanoTime() >= valveUntilNanos) consecutiveSuggestionNulls = 0;
        }
    }

    /**
     * Accounts for one suggestion null about to happen. Returns false —
     * pass the unit through untouched instead — while the safety valve is
     * latched, and trips the valve (with a WARNING log) when
     * {@link #MAX_CONSECUTIVE_SUGGESTION_NULLS} nulls already happened in a
     * row. The first null of each kind+marker pair logs a diagnostic line
     * with the running counts.
     */
    private static boolean noteSuggestionNull(String kind, String marker) {
        String logLine = null;
        boolean allowed;
        synchronized (VALVE_LOCK) {
            long now = System.nanoTime();
            if (now < valveUntilNanos) {
                allowed = false;
            } else if (consecutiveSuggestionNulls >= MAX_CONSECUTIVE_SUGGESTION_NULLS) {
                valveUntilNanos = now + VALVE_WINDOW_NANOS;
                consecutiveSuggestionNulls = 0;
                logLine = "(Eclipse 2 | HideSuggested): ⚠️ safety valve tripped after "
                        + MAX_CONSECUTIVE_SUGGESTION_NULLS + " consecutive suggestion nulls (last kind="
                        + kind + ", marker=" + marker + ", total=" + suggestionNullCount
                        + "); passing units through untouched for 3s";
                allowed = false;
            } else {
                consecutiveSuggestionNulls++;
                suggestionNullCount++;
                allowed = true;
                logFirstHit(kind + "|" + marker,
                        "(Eclipse 2 | HideSuggested): hiding kind=" + kind + " marker=" + marker
                                + " consecutive=" + consecutiveSuggestionNulls
                                + " total=" + suggestionNullCount);
            }
        }
        if (logLine != null) ModuleLog.line(logLine);
        return allowed;
    }

    /** First non-null value among {@code target}'s Media-typed slots, or null. */
    private static Object firstMediaValue(Object target, Field[] mediaFields) {
        for (Field f : mediaFields) {
            try {
                Object value = f.get(target);
                if (value != null) return value;
            } catch (Throwable ignored) {}
        }
        return null;
    }

    /**
     * Bounded nested Media search for wrapper-form units: breadth-first over
     * the accessible fields, returning the first Media-typed slot value found
     * on a descendant. Same slot criterion as the direct scan. Media/User
     * values are never entered, scalars and collections are skipped, and the
     * walk is capped ({@link #MAX_MEDIA_SEARCH_DEPTH},
     * {@link #MAX_MEDIA_SEARCH_NODES}) so a cyclic or huge graph is safe. A
     * miss only means "not identified" (the unit passes through), never a
     * wrong null.
     */
    private static Object findNestedMedia(Object result) {
        List<Object> level = new ArrayList<>();
        level.add(result);
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        seen.add(result);
        int visited = 0;
        for (int depth = 0; depth < MAX_MEDIA_SEARCH_DEPTH && !level.isEmpty(); depth++) {
            List<Object> next = new ArrayList<>();
            for (Object node : level) {
                for (Field f : shapeFor(node.getClass()).allFields) {
                    Object value;
                    try {
                        value = f.get(node);
                    } catch (Throwable ignored) {
                        continue;
                    }
                    if (value == null || isScalarValue(value) || !seen.add(value)) continue;
                    if (++visited > MAX_MEDIA_SEARCH_NODES) return null;
                    FeedItemShape nestedShape = shapeFor(value.getClass());
                    Object media = firstMediaValue(value, nestedShape.mediaFields);
                    if (media != null) return media;
                    if (isWrapperNode(value)) next.add(value);
                }
            }
            level = next;
        }
        return null;
    }

    /** Values that never hold a feed payload: strings, boxed primitives, enums, collections. */
    private static boolean isScalarValue(Object value) {
        return value instanceof CharSequence || value instanceof Number || value instanceof Boolean
                || value instanceof Character || value instanceof Enum<?>
                || value instanceof java.util.Collection || value instanceof java.util.Map;
    }

    /**
     * Whether a value is worth walking into: not a scalar, not the Media model
     * and not the User model. Those two are leaves for this search (their own
     * fields are post/author data, not feed wrappers).
     */
    private static boolean isWrapperNode(Object value) {
        if (value == null || isScalarValue(value)) return false;
        if (value.getClass().getSimpleName().equals("Media")) return false;
        if (IgModels.isUser(value)) return false;
        return true;
    }

    /**
     * Text evidence that the unit is a suggestion, as a diagnostic string, or
     * null: an unconnected source name in a String field of the unit (or one
     * level down), a "Suggested ..." title there, or a Media accessibility
     * caption of the exact "Suggested Photo/Reel by ..." shape. A caption is
     * only trusted in that exact shape, so an ordinary caption that happens
     * to start with "Suggested" cannot hide a normal post.
     */
    private static String suggestedTextMarker(Object result, FeedItemShape shape, Object media) {
        String caption = IgModels.readString(media, "accessibility_caption");
        if (isSuggestedTitle(caption, true)) {
            return "accessibility_caption=" + shortenForLog(caption);
        }
        String direct = suggestedTextIn(result, shape);
        if (direct != null) return direct;
        for (Field f : shape.allFields) {
            Object nested;
            try {
                nested = f.get(result);
            } catch (Throwable ignored) {
                continue;
            }
            if (!isWrapperNode(nested)) continue;
            String marker = suggestedTextIn(nested, shapeFor(nested.getClass()));
            if (marker != null) return marker;
        }
        return null;
    }

    private static String suggestedTextIn(Object target, FeedItemShape shape) {
        for (Field f : shape.allFields) {
            if (f.getType() != String.class) continue;
            String value;
            try {
                value = (String) f.get(target);
            } catch (Throwable ignored) {
                continue;
            }
            String source = unconnectedSourceName(value);
            if (source != null) return "source=" + source;
            if (isSuggestedTitle(value, false)) return "title=" + shortenForLog(value);
        }
        return null;
    }

    /**
     * The unconnected source name {@code value} carries, or null. Shared by
     * the Media inventory_source read and the unit's text scan so both accept
     * exactly the same values.
     */
    static String unconnectedSourceName(String value) {
        if (value == null) return null;
        String s = value.trim().toLowerCase(Locale.ROOT);
        if (UNCONNECTED_SOURCES.contains(s) || s.startsWith("recommended_")
                || s.endsWith("_unconnected")) {
            return s;
        }
        return null;
    }

    /**
     * Whether a string reads as Instagram's "Suggested" label. A Media's
     * string must be the exact accessibility shape ("Suggested Photo by ..."
     * / "Suggested Reel by ..."); any other object's may be a plain
     * "Suggested ..." title. Long strings (captions) never count.
     */
    static boolean isSuggestedTitle(String value, boolean mediaCaption) {
        if (value == null) return false;
        String v = value.trim().toLowerCase(Locale.ROOT);
        if (v.isEmpty() || v.length() > MAX_SUGGESTED_TEXT_LENGTH) return false;
        if (mediaCaption) {
            return v.startsWith(SUGGESTED_MEDIA_PHOTO) || v.startsWith(SUGGESTED_MEDIA_REEL);
        }
        return v.equals("suggested") || v.startsWith("suggested ");
    }

    /**
     * Whether the viewer follows the post's author: TRUE/FALSE when a User
     * model says, null when unreadable. FALSE is exactly when Instagram draws
     * the inline Follow button on a suggested post's header; null stays
     * "unknown" so the caller never hides on a guess.
     */
    private static Boolean authorFollowState(Object media) {
        if (media == null) return null;
        try {
            Object user = IgModels.read(media, "user");
            if (user == null) return null;
            Boolean following = IgModels.readBoolean(user, "following");
            if (following == null) {
                following = IgModels.readBoolean(IgModels.read(user, "friendship_status"), "following");
            }
            return following;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Pure suggestion decision for one unit. Every argument is an observation
     * already read from the item; null/false means "not observed", never "not
     * a suggestion", so an unreadable unit is kept (fail-safe).
     *
     * <p>Hide only on positive evidence, in this order:
     * <ul>
     *   <li>an account-suggestion kind with no Media: the row has no post;</li>
     *   <li>a Media source marker (unconnected inventory source): Instagram's
     *       own word for why the post is in the feed, whatever the kind slot
     *       says. The is_ayf_media flag is only corroborating: its exact
     *       meaning is not device-verified, so alone it never hides a post;</li>
     *   <li>a suggested header/source text: Instagram's own label;</li>
     *   <li>a suggestion kind whose author the viewer does not follow: the
     *       inline Follow button case. EXPLORE_STORY is also the kind of
     *       regular explore units, so the kind alone is never enough.</li>
     * </ul>
     * Everything else answers null and the unit stays.
     */
    static String suggestionEvidence(String kind, boolean hasMedia, String mediaMarker,
            String textMarker, Boolean authorFollowing) {
        boolean suggestionKind = kind != null && SUGGESTION_KINDS.contains(kind);
        if (kind != null && ACCOUNT_SUGGESTION_KINDS.contains(kind) && !hasMedia) {
            return "kind=" + kind + "+noMedia";
        }
        if (mediaMarker != null) {
            boolean ayfOnly = mediaMarker.startsWith("is_ayf_media");
            boolean corroborated = suggestionKind || textMarker != null
                    || Boolean.FALSE.equals(authorFollowing);
            if (!ayfOnly || corroborated) return "media:" + mediaMarker;
        }
        if (hasMedia && textMarker != null) return "text:" + textMarker;
        if (hasMedia && suggestionKind && Boolean.FALSE.equals(authorFollowing)) {
            return "kind=" + kind + "+notFollowing";
        }
        return null;
    }

    private static String shortenForLog(String value) {
        if (value == null) return "null";
        String v = value.trim();
        return v.length() <= 40 ? v : v.substring(0, 40) + "…";
    }

    public void install(DexKitBridge bridge, ClassLoader classLoader) {
        XC_MethodHook filterHook = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) { io.github.somilkhan.instaeclipse2.utils.core.JitGuard.tick(param.method);
                if (!FeatureFlags.hideSuggestionsInFeed && !FeatureFlags.hideThreadsSuggestions
                        && !FeatureFlags.hideLikedPosts) return;

                Object result = param.getResult();
                if (result == null) return;

                // Safety valve latch: while tripped, every unit passes
                // untouched (all rules below stand down for the window).
                if (isValveActive()) return;

                // Per-class field cache (2.11): no per-item reflection scan.
                FeedItemShape shape = shapeFor(result.getClass());

                // Positive identification only (B10b DEV-1 retest): never null
                // an item merely because its direct Media slot is empty. On
                // IG 457 most units arrive as variant wrappers whose Media is
                // nested inside a payload field, so "direct Media == null"
                // also matches ordinary posts and emptied the whole cold feed.
                // An item is nulled only when positively identified.
                //
                // The suggestion rule runs on every shape, wrappers included:
                // it nulls only on positive evidence (suggestionEvidence), so
                // a wrapper it cannot classify passes through. Evidence, in
                // order: an account-suggestion kind with no Media; a Media
                // whose inventory_source is an unconnected source (the
                // is_ayf_media flag only corroborates); a "Suggested ..."
                // header/source text, or a Media accessibility caption of that
                // exact shape; a suggestion kind whose author the viewer does
                // not follow (the inline Follow button case). Kind alone never
                // nulls: EXPLORE_STORY is also the kind of regular explore
                // units. Never past the safety valve (8 consecutive suggestion
                // nulls pass the rest of the burst through untouched).
                if (FeatureFlags.hideSuggestionsInFeed) {
                    String kind = suggestionKindName(result, shape);
                    Object unitMedia = firstMediaValue(result, shape.mediaFields);
                    if (unitMedia == null) unitMedia = findNestedMedia(result);
                    String marker = suggestionEvidence(kind, unitMedia != null,
                            suggestionMarker(unitMedia),
                            suggestedTextMarker(result, shape, unitMedia),
                            authorFollowState(unitMedia));
                    if (marker != null && noteSuggestionNull(kind, marker)) {
                        param.setResult(null);
                        return;
                    }
                    if (kind != null && marker == null) {
                        String passWhy = unitMedia == null ? "noMedia" : "noMarker";
                        logFirstHit("PASS|" + kind + "|" + passWhy,
                                "(Eclipse 2 | HideSuggested): " + kind + " passed (marker absent: "
                                        + passWhy + ")");
                    }
                    noteSuggestionPass();
                }

                // Type guard (2.6) for the remaining rules: only the verified
                // FeedItem union class is trusted there. Unverified result
                // types (variant wrappers) pass through untouched; nulling
                // them on "no direct Media" removed every real post from the
                // cold-parsed feed. The suggestion rule above already ran on
                // them, with positive markers only.
                if (!shape.verifiedUnion) return;

                Object media = firstMediaValue(result, shape.mediaFields);
                if (media != null) {
                    // Real post: only hidden when "Hide liked posts" is on and you already liked it.
                    // Applied at parse time, so a post liked now disappears on the next refresh.
                    if (FeatureFlags.hideLikedPosts && isLiked(media)) param.setResult(null);
                    return;
                }

                boolean isThreadsUnit = false;
                for (Field f : shape.threadsFields) {
                    try {
                        if (f.get(result) != null) { isThreadsUnit = true; break; }
                    } catch (Throwable ignored) {}
                }
                if (isThreadsUnit) {
                    if (FeatureFlags.hideThreadsSuggestions) param.setResult(null);
                    return;
                }

                if (!FeatureFlags.hideLikedPosts) return;
                // Wrapper form with no direct Media: a nested Media proves a
                // post (pass), unless that Media is positively liked (has_liked).
                Object nestedMedia = findNestedMedia(result);
                if (nestedMedia != null && isLiked(nestedMedia)) param.setResult(null);
                // No Media direct or nested, no Threads slot: unidentified
                // unit — pass untouched.
            }
        };

        resolveHasLikedGetter(bridge, classLoader);

        if (DexKitCache.isCacheValid()) {
            String cached = DexKitCache.loadString(CACHE_KEY_PARSER);
            if (cached != null) {
                try {
                    hookBridgeMethod(cached, classLoader, filterHook);
                    markHookedForEnabledFlags();
                    return;
                } catch (Throwable t) {
                    ModuleLog.line("(Eclipse 2 | HideSuggested): ⚠️ Cache hook failed: " + t.getMessage());
                }
            }
        }

        try {
            // StringTables: on 458 these literals live in the shared X.0000 string table, and a
            // plain usingStrings() query would match the table itself (and hook nothing useful).
            List<MethodData> methods = StringTables.findMethodUsingStrings(bridge, null,
                    "clips_netego", "suggested_users", "Unknown FeedItem Type");
            // 458 dropped "Unknown FeedItem Type"; the FeedItem parser is the JSON parser that
            // reads the "clips_netego" key. Enum initialisers use that string too, so require
            // the parser method name.
            if (methods.isEmpty()) {
                methods = StringTables.findMethodUsingStrings(bridge,
                        m -> m.name("unsafeParseFromJson"), "clips_netego");
            }
            if (methods.isEmpty()) {
                methods = StringTables.findMethodUsingStrings(bridge, null, "clips_netego", "media_or_ad");
            }
            if (methods.isEmpty()) {
                methods = StringTables.findMethodUsingStrings(bridge, null,
                        "clips_netego", "stories_netego", "bloks_netego");
            }

            if (methods.isEmpty()) {
                ModuleLog.line("(Eclipse 2 | HideSuggested): ❌ FeedItem parser not found.");
                return;
            }

            String targetClass = null;
            for (MethodData md : methods) {
                if (hasParserBridge(md.getClassName(), classLoader)) {
                    targetClass = md.getClassName();
                    break;
                }
            }
            if (targetClass == null) {
                ModuleLog.line("(Eclipse 2 | HideSuggested): ❌ FeedItem parser not found ("
                        + methods.size() + " candidates without a parser bridge).");
                return;
            }
            DexKitCache.saveString(CACHE_KEY_PARSER, targetClass);
            hookBridgeMethod(targetClass, classLoader, filterHook);
            markHookedForEnabledFlags();
            ModuleLog.line("(Eclipse 2 | HideSuggested): ✅ Hooked: " + targetClass);

        } catch (Throwable t) {
            ModuleLog.line("(Eclipse 2 | HideSuggested): ❌ Exception: " + t.getMessage());
        }
    }

    /**
     * First valid {@code has_liked} getter among {@code candidates}: a non-bridge,
     * non-synthetic {@code ()Boolean} method declared on {@code owner} (or a subclass).
     * A variant returning several candidates used to fail outright ({@code size() != 1}
     * was treated as "not found"), which killed only the Hide-liked sub-rule while the
     * parser hook installed fine. Now more than one candidate is fine — the first valid
     * one wins; failure is reserved for zero valid candidates. Pure, unit-tested.
     */
    static Method pickHasLikedGetter(List<Method> candidates, Class<?> owner) {
        if (candidates == null) return null;
        for (Method m : candidates) {
            if (m == null || m.isBridge() || m.isSynthetic()) continue;
            if (m.getReturnType() != Boolean.class) continue;
            if (m.getParameterCount() != 0) continue;
            if (owner != null && !owner.isAssignableFrom(m.getDeclaringClass())) continue;
            return m;
        }
        return null;
    }

    /** Whether the IgModels hashed accessor can read {@code has_liked} on the media class. */
    private static boolean resolveHashedMedia(ClassLoader classLoader) {
        try {
            Class<?> media = IgModels.mediaClass(classLoader);
            if (media != null && IgModels.accessor(media) != null) {
                hashedMediaClass = media;
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static void resolveHasLikedGetter(DexKitBridge bridge, ClassLoader classLoader) {
        IgModels.ensure(bridge, classLoader);
        try {
            if (DexKitCache.isCacheValid()) {
                Method cached = DexKitCache.loadMethod(CACHE_KEY_HAS_LIKED, classLoader);
                if (cached != null) { hasLikedGetter = cached; return; }
            }
            // IgModels hashed accessor first where the code path supports it (IG 458+ has no
            // typed getter at all): resolve it up front so the Hide-liked rule still works
            // when the typed query below finds nothing usable. A valid typed getter found
            // afterwards still wins in isLiked(); this only guarantees the fallback exists.
            boolean hashedReady = resolveHashedMedia(classLoader);

            String[] owners = {IgModels.mediaClassName(),
                    "com.instagram.feed.media.LiveTreeMediaDict"};
            for (String owner : owners) {
                List<MethodData> found;
                try {
                    found = DexKitQueryCache.findMethod(bridge, FindMethod.create().matcher(MethodMatcher.create()
                            .declaredClass(owner)
                            .usingEqStrings(java.util.List.of("has_liked"))
                            .returnType("java.lang.Boolean")
                            .paramCount(0)));
                } catch (Throwable t) { continue; }
                if (found == null || found.isEmpty()) continue;
                Class<?> ownerClass = null;
                try {
                    ownerClass = Class.forName(owner, false, classLoader);
                } catch (Throwable ignored) {
                }
                List<Method> resolved = new ArrayList<>(found.size());
                for (MethodData md : found) {
                    try {
                        Method m = md.getMethodInstance(classLoader);
                        if (m != null) resolved.add(m);
                    } catch (Throwable ignored) {
                    }
                }
                Method picked = pickHasLikedGetter(resolved, ownerClass);
                if (picked == null) {
                    ModuleLog.line("(Eclipse 2 | HideLiked): ⚠️ has_liked: " + found.size()
                            + " candidate(s) on " + owner + ", none valid (()Boolean on owner)");
                    continue;
                }
                picked.setAccessible(true);
                hasLikedGetter = picked;
                DexKitCache.saveMethod(CACHE_KEY_HAS_LIKED, picked);
                ModuleLog.line("(Eclipse 2 | HideLiked): ✅ has_liked getter " + owner + "." + picked.getName()
                        + (found.size() > 1 ? " (picked first valid of " + found.size() + " candidates)" : ""));
                return;
            }
            if (hashedReady) {
                ModuleLog.line("(Eclipse 2 | HideLiked): ✅ has_liked via "
                        + IgModels.accessor(hashedMediaClass).getName() + "(hash)");
                return;
            }
            ModuleLog.line("(Eclipse 2 | HideLiked): ❌ has_liked getter not found (typed query on "
                    + String.join(", ", owners) + " found no valid ()Boolean; IgModels hashed accessor unavailable)");
        } catch (Throwable t) {
            ModuleLog.line("(Eclipse 2 | HideLiked): ❌ " + t.getMessage());
        }
    }

    public static boolean isLiked(Object media) {
        Method getter = hasLikedGetter;
        if (media == null) return false;
        if (getter == null) return isLikedHashed(media);
        try {
            Object target = media;
            Class<?> owner = getter.getDeclaringClass();
            if (!owner.isInstance(media)) {
                target = null;
                for (Field f : media.getClass().getDeclaredFields()) {
                    if (!owner.isAssignableFrom(f.getType())) continue;
                    f.setAccessible(true);
                    target = f.get(media);
                    break;
                }
                if (target == null) return false;
            }
            return Boolean.TRUE.equals(getter.invoke(target));
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean isLikedHashed(Object media) {
        Class<?> owner = hashedMediaClass;
        if (owner == null) return false;
        try {
            Object target = media;
            if (!owner.isInstance(media)) {
                target = null;
                for (Field f : media.getClass().getDeclaredFields()) {
                    if (!owner.isAssignableFrom(f.getType())) continue;
                    f.setAccessible(true);
                    target = f.get(media);
                    break;
                }
                if (target == null) return false;
            }
            return Boolean.TRUE.equals(IgModels.readBoolean(target, "has_liked"));
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** True when the class has the bridge parse methods this hook attaches to. */
    private static boolean hasParserBridge(String className, ClassLoader classLoader) {
        try {
            for (Method m : Class.forName(className, false, classLoader).getDeclaredMethods()) {
                if (m.isBridge() && m.getName().equals("unsafeParseFromJson")) return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private void hookBridgeMethod(String className, ClassLoader classLoader, XC_MethodHook hook)
            throws ClassNotFoundException {
        Class<?> clazz = Class.forName(className, false, classLoader);
        for (Method m : clazz.getDeclaredMethods()) {
            if (m.isBridge()) {
                XposedBridge.hookMethod(m, hook);
            }
        }
    }

    // Mark the feature(s) as hooked as soon as the filter is successfully attached, rather
    // than waiting for a matching feed item to actually be filtered at runtime. The status
    // toast is built ~1.5s after the main activity's onCreate — whether a suggestion/Threads
    // unit has scrolled into the feed by then is essentially random, so gating the status on
    // that produced a false ❌ even when the hook was installed and working correctly.
    private void markHookedForEnabledFlags() {
        if (FeatureFlags.hideSuggestionsInFeed) FeatureStatusTracker.setHooked("HideSuggestionsInFeed");
        if (FeatureFlags.hideThreadsSuggestions) FeatureStatusTracker.setHooked("HideThreadsSuggestions");
        if (FeatureFlags.hideLikedPosts && (hasLikedGetter != null || hashedMediaClass != null)) FeatureStatusTracker.setHooked("HideLikedPosts");
    }
}
