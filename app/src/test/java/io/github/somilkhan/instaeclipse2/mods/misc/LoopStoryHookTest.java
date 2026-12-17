package io.github.somilkhan.instaeclipse2.mods.misc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Story Loop decision logic: when the replay check is forced, which {@code (int)} seek is the
 * absolute one, and which player field counts as the current story item. The hook installation
 * itself needs Instagram's dex and a device; it is verified with hook-verify, not here.
 */
public class LoopStoryHookTest {

    @Test public void forcesReplayOnlyInsideACompletionCall() {
        assertTrue(LoopStoryHook.shouldForce(true, 1));
        assertTrue("nested completion calls still force", LoopStoryHook.shouldForce(true, 2));
        assertFalse("outside the completion handler", LoopStoryHook.shouldForce(true, 0));
        assertFalse("never negative", LoopStoryHook.shouldForce(true, -1));
        assertFalse("feature off", LoopStoryHook.shouldForce(false, 1));
        assertFalse(LoopStoryHook.shouldForce(false, 0));
    }

    @Test public void picksTheOnlySeekThatDoesNotReadThePosition() {
        List<LoopStoryHook.SeekCandidate> probes = Arrays.asList(
                new LoopStoryHook.SeekCandidate("A01", true),
                new LoopStoryHook.SeekCandidate("A02", false));
        assertEquals("A02", LoopStoryHook.pickAbsoluteSeek(probes));
    }

    @Test public void twoNonReadingSeeksAreAmbiguous() {
        List<LoopStoryHook.SeekCandidate> probes = Arrays.asList(
                new LoopStoryHook.SeekCandidate("A01", false),
                new LoopStoryHook.SeekCandidate("A02", false));
        assertNull("must not guess between two absolutes", LoopStoryHook.pickAbsoluteSeek(probes));
    }

    @Test public void noNonReadingSeekMeansUnavailable() {
        assertNull(LoopStoryHook.pickAbsoluteSeek(Collections.singletonList(
                new LoopStoryHook.SeekCandidate("A01", true))));
        assertNull(LoopStoryHook.pickAbsoluteSeek(Collections.emptyList()));
        assertNull(LoopStoryHook.pickAbsoluteSeek(null));
    }

    @Test public void onlyTheSameInstanceInATypedFieldIsTheCurrentItem() {
        String item = "story-item";
        assertTrue(LoopStoryHook.sameStoryItem(String.class, item, item));
        assertFalse("another instance", LoopStoryHook.sameStoryItem(String.class, new String("story-item"), item));
        assertFalse("Object fields are too generic to trust", LoopStoryHook.sameStoryItem(Object.class, item, item));
        assertFalse("field does not hold this item type", LoopStoryHook.sameStoryItem(Integer.class, 3, item));
        assertFalse("nothing playing", LoopStoryHook.sameStoryItem(String.class, item, null));
        assertFalse(LoopStoryHook.sameStoryItem(null, item, item));
    }
}
