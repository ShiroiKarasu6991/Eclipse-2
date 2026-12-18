package io.github.somilkhan.instaeclipse2.mods.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.instagram.clips.intf.ClipsViewerSource;

/**
 * Decision logic of the Reels comment-bar hider: which viewer sources keep the bar, when the
 * row may be collapsed, and how the source enum is read from an owner object.
 */
public class HideReelsCommentBarHookTest {

    static class BaseOwner {
        @SuppressWarnings("unused")
        private final ClipsViewerSource source = ClipsViewerSource.CLIPS_TAB;
    }

    static class SubOwner extends BaseOwner {
        @SuppressWarnings("unused")
        private final String unrelated = "x";
    }

    static class NoSourceOwner {
        @SuppressWarnings("unused")
        private final String source = "CLIPS_TAB";
    }

    static class StaticSourceOwner {
        @SuppressWarnings("unused")
        private static final ClipsViewerSource SOURCE = ClipsViewerSource.FEED;
    }

    static class NullSourceOwner {
        @SuppressWarnings("unused")
        private final ClipsViewerSource source = null;
    }

    @Test
    public void featureIsOffUntilWired() {
        assertFalse("featureFlagValue() stays false until the settings switch is wired",
                HideReelsCommentBarHook.featureFlagValue());
    }

    @Test
    public void reelsTabKeepsTheBar() {
        assertFalse(HideReelsCommentBarHook.shouldHide(true, "CLIPS_TAB"));
        assertFalse(HideReelsCommentBarHook.shouldHide(true, "CLIPS_TAB_HOMECOMING"));
    }

    @Test
    public void unknownOrMissingSourceKeepsTheBar() {
        assertFalse(HideReelsCommentBarHook.shouldHide(true, "UNKNOWN"));
        assertFalse(HideReelsCommentBarHook.shouldHide(true, null));
    }

    @Test
    public void otherSourcesHideTheBar() {
        assertTrue(HideReelsCommentBarHook.shouldHide(true, "FEED"));
        assertTrue(HideReelsCommentBarHook.shouldHide(true, "DIRECT"));
        assertTrue(HideReelsCommentBarHook.shouldHide(true, "EXPLORE"));
    }

    @Test
    public void disabledFeatureNeverHides() {
        assertFalse(HideReelsCommentBarHook.shouldHide(false, "FEED"));
        assertFalse(HideReelsCommentBarHook.shouldHide(false, "CLIPS_TAB"));
    }

    @Test
    public void sourceNamesAreExact() {
        // The enum names are upper case; a lookalike must not be treated as the Reels tab.
        assertTrue(HideReelsCommentBarHook.shouldHide(true, "clips_tab"));
    }

    @Test
    public void rowCollapsesOnlyWithoutActionButtons() {
        assertTrue(HideReelsCommentBarHook.collapseRow(null, null));
        assertFalse(HideReelsCommentBarHook.collapseRow(1, null));
        assertFalse(HideReelsCommentBarHook.collapseRow(null, 2));
        assertFalse(HideReelsCommentBarHook.collapseRow(1, 2));
    }

    @Test
    public void sourceEnumIsReadFromTheOwnerHierarchy() {
        assertEquals("CLIPS_TAB", HideReelsCommentBarHook.fieldEnumName(new SubOwner(), ClipsViewerSource.class.getName()));
        assertEquals("FEED", HideReelsCommentBarHook.viewerSourceName(
                new Object() {
                    @SuppressWarnings("unused")
                    private final ClipsViewerSource source = ClipsViewerSource.FEED;
                }));
    }

    @Test
    public void unreadableSourceIsNull() {
        String type = ClipsViewerSource.class.getName();
        assertNull(HideReelsCommentBarHook.fieldEnumName(null, type));
        assertNull(HideReelsCommentBarHook.fieldEnumName(new NoSourceOwner(), type));
        assertNull(HideReelsCommentBarHook.fieldEnumName(new StaticSourceOwner(), type));
        assertNull(HideReelsCommentBarHook.fieldEnumName(new NullSourceOwner(), type));
        assertNull(HideReelsCommentBarHook.fieldEnumName(new SubOwner(), null));
    }
}
