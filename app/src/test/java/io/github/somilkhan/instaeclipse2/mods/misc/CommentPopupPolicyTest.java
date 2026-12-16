package io.github.somilkhan.instaeclipse2.mods.misc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.List;

import org.junit.Test;

public class CommentPopupPolicyTest {

    private static final List<String> NO_MEDIA = Collections.emptyList();
    private static final List<String> MEDIA = Collections.singletonList("https://example.com/a.gif");

    @Test public void mediaShowsWithoutCopyComment() {
        assertTrue(CommentPopupPolicy.shouldShow(false, null, MEDIA));
        assertTrue(CommentPopupPolicy.shouldShow(false, "   ", MEDIA));
        assertTrue(CommentPopupPolicy.shouldShow(false, "text", MEDIA));
    }

    @Test public void textNeedsCopyComment() {
        assertFalse(CommentPopupPolicy.shouldShow(false, "hello", NO_MEDIA));
        assertTrue(CommentPopupPolicy.shouldShow(true, "hello", NO_MEDIA));
    }

    @Test public void nothingToShow() {
        assertFalse(CommentPopupPolicy.shouldShow(true, null, NO_MEDIA));
        assertFalse(CommentPopupPolicy.shouldShow(true, "  ", NO_MEDIA));
        assertFalse(CommentPopupPolicy.shouldShow(false, "", NO_MEDIA));
    }

    @Test public void popupTextStaysBehindTheCopySwitch() {
        assertEquals("", CommentPopupPolicy.popupText(false, "hello"));
        assertEquals("hello", CommentPopupPolicy.popupText(true, "  hello "));
        assertEquals("", CommentPopupPolicy.popupText(true, "   "));
        assertEquals("", CommentPopupPolicy.popupText(true, null));
    }
}
