package io.github.somilkhan.instaeclipse2.mods.feed;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

/**
 * Tracked-views sweep: turning the rounded corners off must restore every view the hook ever
 * clipped (the target can change between layouts: media frame or its video_container host), and
 * a second sweep must not restore the same view twice. The View-level tag/clip guard itself
 * needs Robolectric, which cannot run on this ARM device (native libc.so.6 load failure).
 */
public class RoundedFeedPostsHookTest {

    @Test public void drainUndoesEveryTrackedItemOnceAndEmptiesTheSet() {
        RoundedFeedPostsHook.TrackedViews<String> tracked = new RoundedFeedPostsHook.TrackedViews<>();
        tracked.add("media_frame");
        tracked.add("video_container");

        Map<String, Integer> undone = new HashMap<>();
        assertEquals(2, tracked.drain(item -> undone.merge(item, 1, Integer::sum)));
        assertEquals(Integer.valueOf(1), undone.get("media_frame"));
        assertEquals(Integer.valueOf(1), undone.get("video_container"));

        assertEquals("second sweep has nothing left", 0, tracked.drain(item -> undone.merge(item, 1, Integer::sum)));
        assertEquals(Integer.valueOf(1), undone.get("media_frame"));
        assertEquals(Integer.valueOf(1), undone.get("video_container"));
    }

    @Test public void itemTrackedAgainAfterASweepIsUndoneAgain() {
        RoundedFeedPostsHook.TrackedViews<String> tracked = new RoundedFeedPostsHook.TrackedViews<>();
        tracked.add("media_frame");
        tracked.drain(item -> { });

        tracked.add("media_frame");
        Map<String, Integer> undone = new HashMap<>();
        assertEquals(1, tracked.drain(item -> undone.merge(item, 1, Integer::sum)));
        assertEquals(Integer.valueOf(1), undone.get("media_frame"));
    }

    @Test public void theSameItemTrackedTwiceIsUndoneOnce() {
        RoundedFeedPostsHook.TrackedViews<String> tracked = new RoundedFeedPostsHook.TrackedViews<>();
        tracked.add("media_frame");
        tracked.add("media_frame");

        Map<String, Integer> undone = new HashMap<>();
        assertEquals(1, tracked.drain(item -> undone.merge(item, 1, Integer::sum)));
        assertEquals(Integer.valueOf(1), undone.get("media_frame"));
    }

    @Test public void emptySetSweepsNothing() {
        RoundedFeedPostsHook.TrackedViews<String> tracked = new RoundedFeedPostsHook.TrackedViews<>();
        assertEquals(0, tracked.drain(item -> { throw new AssertionError("nothing to undo"); }));
    }
}
