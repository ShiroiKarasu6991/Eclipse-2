package io.github.somilkhan.instaeclipse2.mods.feed;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.lang.reflect.Method;
import java.util.List;

/**
 * Two pure-logic surfaces of the hook:
 * <ul>
 *   <li>hide-liked {@code has_liked} getter selection: a variant returning more
 *       than one candidate must pick the first valid {@code ()Boolean} on the
 *       owner instead of failing the whole sub-rule; failure is reserved for
 *       zero valid candidates;</li>
 *   <li>suggestion predicate: only positive evidence (kind, Media mark,
 *       "Suggested" label, inline Follow state) hides a unit; an unknown unit
 *       is kept, the feed-empty fail-safe.</li>
 * </ul>
 */
public class HideSuggestedFeedItemsHookTest {

    static class FakeMedia {
        public Boolean hasLikedA() { return Boolean.TRUE; }
        public Boolean hasLikedB() { return Boolean.FALSE; }
        public String displayName() { return "x"; }
        public Boolean likedWithArg(int i) { return Boolean.TRUE; }
    }

    static class OtherMedia {
        public Boolean hasLikedOther() { return Boolean.TRUE; }
    }

    private static Method method(Class<?> owner, String name, Class<?>... params) {
        try {
            return owner.getDeclaredMethod(name, params);
        } catch (NoSuchMethodException e) {
            throw new AssertionError(e);
        }
    }

    @Test public void multipleCandidatesPickFirstValid() {
        List<Method> candidates = List.of(
                method(FakeMedia.class, "displayName"),
                method(FakeMedia.class, "likedWithArg", int.class),
                method(FakeMedia.class, "hasLikedB"),
                method(FakeMedia.class, "hasLikedA"));
        Method picked = HideSuggestedFeedItemsHook.pickHasLikedGetter(candidates, FakeMedia.class);
        assertEquals("first valid ()Boolean on the owner wins among >1 candidates",
                method(FakeMedia.class, "hasLikedB"), picked);
    }

    @Test public void singleValidCandidateIsPicked() {
        Method picked = HideSuggestedFeedItemsHook.pickHasLikedGetter(
                List.of(method(FakeMedia.class, "hasLikedA")), FakeMedia.class);
        assertEquals("hasLikedA", picked.getName());
    }

    @Test public void zeroValidCandidatesFail() {
        List<Method> candidates = List.of(
                method(FakeMedia.class, "displayName"),
                method(FakeMedia.class, "likedWithArg", int.class));
        assertNull(HideSuggestedFeedItemsHook.pickHasLikedGetter(candidates, FakeMedia.class));
        assertNull(HideSuggestedFeedItemsHook.pickHasLikedGetter(List.of(), FakeMedia.class));
        assertNull(HideSuggestedFeedItemsHook.pickHasLikedGetter(null, FakeMedia.class));
    }

    @Test public void candidateFromWrongOwnerIsSkipped() {
        List<Method> candidates = List.of(
                method(OtherMedia.class, "hasLikedOther"),
                method(FakeMedia.class, "hasLikedA"));
        Method picked = HideSuggestedFeedItemsHook.pickHasLikedGetter(candidates, FakeMedia.class);
        assertEquals("hasLikedA", picked.getName());
        assertNull(HideSuggestedFeedItemsHook.pickHasLikedGetter(
                List.of(method(OtherMedia.class, "hasLikedOther")), FakeMedia.class));
    }

    @Test public void nullOwnerOnlyAppliesShapeChecks() {
        Method picked = HideSuggestedFeedItemsHook.pickHasLikedGetter(
                List.of(method(OtherMedia.class, "hasLikedOther")), null);
        assertEquals("hasLikedOther", picked.getName());
    }

    // --- Suggestion predicate -------------------------------------------------
    // Pure decision inputs are observations (kind, media present, Media mark,
    // text mark, author-follow state). Missing observation = null/false and
    // must never hide: the feed-empty fail-safe.

    @Test public void accountSuggestionRowWithoutMediaIsHidden() {
        assertNotNull("a SUGGESTED_USERS row carries no post: kind alone is positive",
                HideSuggestedFeedItemsHook.suggestionEvidence(
                        "SUGGESTED_USERS", false, null, null, null));
        assertNotNull(HideSuggestedFeedItemsHook.suggestionEvidence(
                "TYA_SUGGESTIONS_IN_FEED_UNIT", false, null, null, Boolean.TRUE));
    }

    @Test public void markedMediaIsHiddenWhateverTheKindSlotSays() {
        assertNotNull("a MEDIA-kind unit with an unconnected source is still a suggestion",
                HideSuggestedFeedItemsHook.suggestionEvidence(
                        "MEDIA", true, "inventory_source=mixed_unconnected", null, Boolean.TRUE));
        assertNotNull(HideSuggestedFeedItemsHook.suggestionEvidence(
                "EXPLORE_STORY", true, "is_ayf_media=true", null, null));
    }

    @Test public void ayfFlagAloneNeverHidesANormalPost() {
        assertNull("is_ayf_media's exact meaning is unverified: alone it must not hide",
                HideSuggestedFeedItemsHook.suggestionEvidence(
                        "MEDIA", true, "is_ayf_media=true", null, Boolean.TRUE));
        assertNotNull("with a suggestion kind it corroborates",
                HideSuggestedFeedItemsHook.suggestionEvidence(
                        "EXPLORE_STORY", true, "is_ayf_media=true", null, null));
        assertNotNull("with the inline Follow state it corroborates",
                HideSuggestedFeedItemsHook.suggestionEvidence(
                        "MEDIA", true, "is_ayf_media=true", null, Boolean.FALSE));
    }

    @Test public void suggestedHeaderTextHidesAPostEvenWithAnUnknownKind() {
        assertNotNull(HideSuggestedFeedItemsHook.suggestionEvidence(
                null, true, null, "title=Suggested for you", null));
        assertNotNull(HideSuggestedFeedItemsHook.suggestionEvidence(
                null, true, null, "accessibility_caption=Suggested Photo by Paul Walker", null));
    }

    @Test public void suggestedPostFromAnAuthorYouDoNotFollowIsHidden() {
        assertNotNull("EXPLORE_STORY + inline Follow (not following)",
                HideSuggestedFeedItemsHook.suggestionEvidence(
                        "EXPLORE_STORY", true, null, null, Boolean.FALSE));
    }

    @Test public void normalPostIsKept() {
        assertNull("MEDIA post from a followed account",
                HideSuggestedFeedItemsHook.suggestionEvidence(
                        "MEDIA", true, null, null, Boolean.TRUE));
        assertNull("not following alone, with no suggestion kind or label, is not enough",
                HideSuggestedFeedItemsHook.suggestionEvidence(
                        "MEDIA", true, null, null, Boolean.FALSE));
        assertNull("EXPLORE_STORY unit from a followed account",
                HideSuggestedFeedItemsHook.suggestionEvidence(
                        "EXPLORE_STORY", true, null, null, Boolean.TRUE));
        assertNull(HideSuggestedFeedItemsHook.suggestionEvidence(
                "SUGGESTED_USERS", true, null, null, Boolean.TRUE));
    }

    @Test public void unknownUnitIsKeptFailSafe() {
        assertNull("nothing readable at all",
                HideSuggestedFeedItemsHook.suggestionEvidence(null, false, null, null, null));
        assertNull("suggestion kind but no Media and no mark",
                HideSuggestedFeedItemsHook.suggestionEvidence(
                        "EXPLORE_STORY", false, null, null, Boolean.FALSE));
        assertNull("Media but no mark, kind, label or follow state",
                HideSuggestedFeedItemsHook.suggestionEvidence(
                        null, true, null, null, null));
    }

    @Test public void markerNameMatchesOnlyInstagramUnconnectedSources() {
        assertEquals("inventory_source=explore_story",
                HideSuggestedFeedItemsHook.suggestionMarkerName("explore_story", null));
        assertEquals("inventory_source=recommended_in_feed_recs",
                HideSuggestedFeedItemsHook.suggestionMarkerName("Recommended_In_Feed_Recs", null));
        assertEquals("inventory_source=foo_unconnected",
                HideSuggestedFeedItemsHook.suggestionMarkerName("foo_unconnected", Boolean.FALSE));
        assertEquals("is_ayf_media=true",
                HideSuggestedFeedItemsHook.suggestionMarkerName(null, Boolean.TRUE));
        assertNull(HideSuggestedFeedItemsHook.suggestionMarkerName("feed", Boolean.FALSE));
        assertNull(HideSuggestedFeedItemsHook.suggestionMarkerName(null, null));
    }

    @Test public void suggestedTitleOnlyTrustsExactShapes() {
        assertTrue(HideSuggestedFeedItemsHook.isSuggestedTitle("Suggested for you", false));
        assertTrue(HideSuggestedFeedItemsHook.isSuggestedTitle("  Suggested  ", false));
        assertTrue(HideSuggestedFeedItemsHook.isSuggestedTitle(
                "Suggested Photo by Paul Walker, 2,50,129 likes", true));
        assertTrue(HideSuggestedFeedItemsHook.isSuggestedTitle(
                "Suggested Reel by Musharaf Mushtaq", true));
        assertFalse(HideSuggestedFeedItemsHook.isSuggestedTitle("Photo by Aatman Living", true));
        assertFalse("a caption that merely starts with the word is not a header",
                HideSuggestedFeedItemsHook.isSuggestedTitle(
                        "Suggested reading for a long caption that goes on and on", true));
        assertFalse(HideSuggestedFeedItemsHook.isSuggestedTitle(null, false));
    }
}
