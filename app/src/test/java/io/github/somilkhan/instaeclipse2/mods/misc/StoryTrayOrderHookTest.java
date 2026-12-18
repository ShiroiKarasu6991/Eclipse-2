package io.github.somilkhan.instaeclipse2.mods.misc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure ordering of the story tray: priority accounts first in list order, then unwatched
 * stories, then watched ones, by a stable sort, with special entries keeping their slots.
 */
public class StoryTrayOrderHookTest {

    /** Reels read as their mapped state, unseen when unmapped. */
    private static StoryTrayOrderHook.Seen seen(Map<Object, Integer> states) {
        return reel -> states.getOrDefault(reel, StoryTrayOrderHook.UNSEEN);
    }

    /** Reels read as their mapped account, none when unmapped. */
    private static StoryTrayOrderHook.Name named(Map<Object, String> names) {
        return names::get;
    }

    private static final StoryTrayOrderHook.Name NO_NAMES = reel -> null;

    private static List<Object> reels(Object... values) {
        return new ArrayList<>(Arrays.asList(values));
    }

    private static List<Object> order(List<Object> reels, List<String> priority,
                                      Map<Object, Integer> states, Map<Object, String> names) {
        return StoryTrayOrderHook.order(reels, true, priority, seen(states), named(names));
    }

    private static List<Object> order(List<Object> reels, List<String> priority, Map<Object, Integer> states) {
        return order(reels, priority, states, Collections.emptyMap());
    }

    // --- accounts parsing ------------------------------------------------------

    @Test public void normalizeTrimsAndLowercasesAndDropsTheAt() {
        assertEquals("alice", StoryTrayOrderHook.normalize("  @Alice "));
        assertEquals("a.b_c", StoryTrayOrderHook.normalize("A.B_C"));
        assertEquals("alice", StoryTrayOrderHook.normalize("@@ alice"));
        assertNull(StoryTrayOrderHook.normalize(null));
        assertNull(StoryTrayOrderHook.normalize("   "));
        assertNull(StoryTrayOrderHook.normalize("@"));
    }

    @Test public void accountsKeepTheFirstLineFirstAndDropRepeats() {
        assertEquals(Arrays.asList("bob", "alice", "carol"),
                StoryTrayOrderHook.accounts("@Bob, alice\nALICE\r\ncarol"));
        assertEquals(Collections.singletonList("alice"), StoryTrayOrderHook.accounts("alice"));
        assertTrue(StoryTrayOrderHook.accounts(null).isEmpty());
        assertTrue(StoryTrayOrderHook.accounts("  ").isEmpty());
        assertTrue(StoryTrayOrderHook.accounts("@, ,\n").isEmpty());
    }

    // --- fail-safe exits -------------------------------------------------------

    @Test public void disabledReturnsTheSameList() {
        List<Object> tray = reels("watched", "unseen");
        Map<Object, Integer> states = Map.of("watched", StoryTrayOrderHook.WATCHED);
        assertSame(tray, StoryTrayOrderHook.order(tray, false, Collections.emptyList(),
                seen(states), NO_NAMES));
    }

    @Test public void shortOrNullTraysAreUntouched() {
        assertSame(null, StoryTrayOrderHook.order(null, true, Collections.emptyList(),
                seen(Collections.emptyMap()), NO_NAMES));
        List<Object> one = reels("watched");
        assertSame(one, order(one, Collections.emptyList(), Map.of("watched", StoryTrayOrderHook.WATCHED)));
        List<Object> empty = reels();
        assertSame(empty, order(empty, Collections.emptyList(), Collections.emptyMap()));
    }

    @Test public void alreadyOrderedListComesBackAsItself() {
        List<Object> tray = reels("a", "b");
        assertSame(tray, order(tray, Collections.emptyList(), Collections.emptyMap()));
    }

    @Test public void allPinnedComesBackAsItself() {
        List<Object> tray = reels("ad", "own");
        Map<Object, Integer> states = Map.of("ad", StoryTrayOrderHook.PINNED, "own", StoryTrayOrderHook.PINNED);
        assertSame(tray, order(tray, Collections.emptyList(), states));
    }

    // --- watched stories go behind unwatched ones ------------------------------

    @Test public void watchedStoriesMoveBehindUnwatchedOnesStably() {
        List<Object> tray = reels("watchedA", "unseenB", "watchedC", "unseenD");
        Map<Object, Integer> states = new HashMap<>();
        states.put("watchedA", StoryTrayOrderHook.WATCHED);
        states.put("watchedC", StoryTrayOrderHook.WATCHED);
        assertEquals(Arrays.asList("unseenB", "unseenD", "watchedA", "watchedC"),
                order(tray, Collections.emptyList(), states));
    }

    @Test public void pinnedEntriesKeepTheirSlots() {
        List<Object> tray = reels("ad1", "watchedA", "unseenB", "ad2");
        Map<Object, Integer> states = new HashMap<>();
        states.put("ad1", StoryTrayOrderHook.PINNED);
        states.put("ad2", StoryTrayOrderHook.PINNED);
        states.put("watchedA", StoryTrayOrderHook.WATCHED);
        assertEquals(Arrays.asList("ad1", "unseenB", "watchedA", "ad2"),
                order(tray, Collections.emptyList(), states));
    }

    @Test public void nullEntriesKeepTheirSlots() {
        List<Object> tray = reels(null, "watched", "unseen");
        Map<Object, Integer> states = Map.of("watched", StoryTrayOrderHook.WATCHED);
        assertEquals(Arrays.asList(null, "unseen", "watched"), order(tray, Collections.emptyList(), states));
    }

    // --- priority accounts come first, in list order ---------------------------

    @Test public void priorityAccountsLeadInListOrder() {
        List<Object> tray = reels("bob", "alice", "carol", "dave");
        Map<Object, String> names = Map.of("bob", "bob", "alice", "alice", "carol", "carol", "dave", "dave");
        assertEquals(Arrays.asList("carol", "alice", "bob", "dave"),
                order(tray, Arrays.asList("carol", "alice"), Collections.emptyMap(), names));
    }

    @Test public void priorityListOrderWinsOverTrayOrder() {
        List<Object> tray = reels("alice", "bob");
        Map<Object, String> names = Map.of("alice", "alice", "bob", "bob");
        assertEquals(Arrays.asList("bob", "alice"),
                order(tray, Arrays.asList("bob", "alice"), Collections.emptyMap(), names));
    }

    @Test public void unlistedAccountsKeepTrayOrderAfterTheListedOnes() {
        List<Object> tray = reels("x", "listed", "y");
        Map<Object, String> names = Map.of("x", "x", "listed", "listed", "y", "y");
        assertEquals(Arrays.asList("listed", "x", "y"),
                order(tray, Collections.singletonList("listed"), Collections.emptyMap(), names));
    }

    @Test public void watchedStoryOfAListedAccountIsNotPulledForward() {
        List<Object> tray = reels("aliceWatched", "bobUnseen");
        Map<Object, Integer> states = Map.of("aliceWatched", StoryTrayOrderHook.WATCHED);
        Map<Object, String> names = Map.of("aliceWatched", "alice", "bobUnseen", "bob");
        assertEquals(Arrays.asList("bobUnseen", "aliceWatched"),
                order(tray, Collections.singletonList("alice"), states, names));
    }

    @Test public void twoReelsOfOnePriorityAccountKeepTheirTrayOrder() {
        List<Object> tray = reels("aliceSecond", "aliceFirst", "bob");
        Map<Object, String> names = Map.of("aliceSecond", "alice", "aliceFirst", "@Alice", "bob", "bob");
        assertEquals(Arrays.asList("aliceSecond", "aliceFirst", "bob"),
                order(tray, Collections.singletonList("alice"), Collections.emptyMap(), names));
    }

    @Test public void unreachableAccountNameKeepsTheReelInTheRest() {
        List<Object> tray = reels("unknown", "bob");
        Map<Object, String> names = Map.of("bob", "bob");
        // "unknown" is not listed (its name can't be read), so it follows the listed "bob".
        assertEquals(Arrays.asList("bob", "unknown"),
                order(tray, Collections.singletonList("bob"), Collections.emptyMap(), names));
    }

    @Test public void priorityAndWatchedCombineInOneStableSort() {
        List<Object> tray = reels("watchedZed", "unseenMia", "pinnedAd", "watchedAlice", "unseenZoe");
        Map<Object, Integer> states = new HashMap<>();
        states.put("watchedZed", StoryTrayOrderHook.WATCHED);
        states.put("watchedAlice", StoryTrayOrderHook.WATCHED);
        states.put("pinnedAd", StoryTrayOrderHook.PINNED);
        Map<Object, String> names = Map.of("watchedZed", "zed", "unseenMia", "mia",
                "watchedAlice", "alice", "unseenZoe", "zoe");
        // Priority zoe first; mia and the watched ones keep their relative order; the pinned
        // ad never leaves its slot (index 2).
        assertEquals(Arrays.asList("unseenZoe", "unseenMia", "pinnedAd", "watchedZed", "watchedAlice"),
                order(tray, Collections.singletonList("zoe"), states, names));
    }

    @Test public void inputListIsNeverMutated() {
        List<Object> tray = reels("watched", "unseen");
        List<Object> copy = new ArrayList<>(tray);
        Map<Object, Integer> states = Map.of("watched", StoryTrayOrderHook.WATCHED);
        List<Object> ordered = order(tray, Collections.emptyList(), states);
        assertEquals(copy, tray);
        assertEquals(Arrays.asList("unseen", "watched"), ordered);
    }

    @Test public void sameSizeAndSameEntriesAfterOrdering() {
        List<Object> tray = reels("a", "b", "c");
        Map<Object, Integer> states = Map.of("a", StoryTrayOrderHook.WATCHED,
                "b", StoryTrayOrderHook.PINNED);
        List<Object> ordered = order(tray, Collections.emptyList(), states);
        assertEquals(tray.size(), ordered.size());
        for (Object reel : tray) assertTrue(ordered.contains(reel));
    }
}
