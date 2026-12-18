package io.github.somilkhan.instaeclipse2.mods.media;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Method;
import java.util.List;

import org.junit.Test;

public class CommentMediaTest {

    static class Session {}
    interface BaseSession {}
    static class SessionImpl extends Session implements BaseSession {}

    static class ExactCache {
        static Object getInstance(Session s) { return null; }
    }

    static class InterfaceCache {
        static Object getInstance(BaseSession s) { return null; }
    }

    static class NoMatchCache {
        static Object getInstance(String s) { return null; }
        static Object getInstance() { return null; }
        static Object getInstance(Session a, Session b) { return null; }
        Object getInstance(Session s) { return null; } // not static
    }

    static class OverloadedCache {
        static Object getInstance(BaseSession s) { return null; }
        static Object getInstance(SessionImpl s) { return null; }
    }

    static class SubCache extends ExactCache {}

    static class Cycle {
        Object next;
    }

    @Test public void resolvesTheDeclaredSupertype() throws Exception {
        Method m = CommentMedia.compatibleSingleArgMethod(ExactCache.class, "getInstance", SessionImpl.class);
        assertEquals(ExactCache.class.getDeclaredMethod("getInstance", Session.class), m);
    }

    @Test public void resolvesAnImplementedInterface() throws Exception {
        Method m = CommentMedia.compatibleSingleArgMethod(InterfaceCache.class, "getInstance", SessionImpl.class);
        assertEquals(InterfaceCache.class.getDeclaredMethod("getInstance", BaseSession.class), m);
    }

    @Test public void picksTheMostSpecificOverload() throws Exception {
        Method m = CommentMedia.compatibleSingleArgMethod(OverloadedCache.class, "getInstance", SessionImpl.class);
        assertEquals(OverloadedCache.class.getDeclaredMethod("getInstance", SessionImpl.class), m);
    }

    @Test public void findsAnInheritedMethod() throws Exception {
        Method m = CommentMedia.compatibleSingleArgMethod(SubCache.class, "getInstance", SessionImpl.class);
        assertEquals(ExactCache.class.getDeclaredMethod("getInstance", Session.class), m);
    }

    @Test public void ignoresWrongNameArityTypeAndNonStatic() {
        assertNull(CommentMedia.compatibleSingleArgMethod(NoMatchCache.class, "getInstance", SessionImpl.class));
        assertNull(CommentMedia.compatibleSingleArgMethod(ExactCache.class, "other", SessionImpl.class));
        assertNull(CommentMedia.compatibleSingleArgMethod(ExactCache.class, "getInstance", String.class));
    }

    private static boolean looksLikeMediaUrl(String url) throws Exception {
        Method m = CommentMedia.class.getDeclaredMethod("looksLikeMediaUrl", String.class);
        m.setAccessible(true);
        return (Boolean) m.invoke(null, url);
    }

    @Test public void acceptsGiphyUrlsOfAnyRendition() throws Exception {
        assertTrue(looksLikeMediaUrl("https://media.giphy.com/media/abc123/giphy.gif"));
        assertTrue(looksLikeMediaUrl("https://media.giphy.com/media/abc123/giphy.mp4"));
    }

    @Test public void acceptsGifPathsAndMetaCdnHosts() throws Exception {
        assertTrue(looksLikeMediaUrl("https://example.com/clip.gif"));
        assertTrue(looksLikeMediaUrl("https://scontent.cdninstagram.com/v/t51.2885-15/a.jpg"));
        assertTrue(looksLikeMediaUrl("https://scontent.xx.fbcdn.net/v/t50.2886-16/a.mp4"));
    }

    @Test public void rejectsNonMediaAndNonHttpValues() throws Exception {
        assertFalse(looksLikeMediaUrl("https://example.com/page"));
        assertFalse(looksLikeMediaUrl("ftp://cdninstagram.com/file"));
        assertFalse(looksLikeMediaUrl("just text"));
        assertFalse(looksLikeMediaUrl(null));
    }

    @Test public void gifUrlOnlyAcceptsClearlyGifValues() {
        assertTrue(CommentMedia.isGifUrl("https://media.giphy.com/media/x/giphy.gif"));
        assertTrue(CommentMedia.isGifUrl("https://example.com/a.gif?x=1"));
        assertFalse(CommentMedia.isGifUrl("https://scontent.cdninstagram.com/v/a.jpg"));
        assertFalse(CommentMedia.isGifUrl("https://example.com/page"));
        assertFalse(CommentMedia.isGifUrl(null));
    }

    // ── GIF info found by shape, no class name ────────────────────────────────
    //
    // The fake models mirror Instagram's obfuscated Giphy schema as the 454 dex shows it:
    // info has two getters returning the images interface, images has a getter returning the
    // rendition interface, rendition has three String getters and Integer width/height.

    interface FakeRendition {
        String A00();      // webp
        String A01();      // mp4
        Integer A02();     // width
        String getUrl();   // the GIF, declared last on purpose
    }

    interface FakeImages {
        FakeRendition A03();
    }

    interface FakeGifInfo {
        FakeImages A04();  // images
        FakeImages A05();  // first_party_cdn_proxied_images
        String getTitle();
    }

    static class FakeRenditionImpl implements FakeRendition {
        public String A00() { return "https://media.giphy.com/media/abc/giphy.webp"; }
        public String A01() { return "https://media.giphy.com/media/abc/giphy.mp4"; }
        public Integer A02() { return 480; }
        public String getUrl() { return "https://media.giphy.com/media/abc/giphy.gif"; }
    }

    static class FakeImagesImpl implements FakeImages {
        public FakeRendition A03() { return new FakeRenditionImpl(); }
    }

    static class FakeGifInfoImpl implements FakeGifInfo {
        public FakeImages A04() { return new FakeImagesImpl(); }
        public FakeImages A05() { return new FakeImagesImpl(); }
        public String getTitle() { return "party"; }
    }

    /** Instagram's selected comment: the raw comment is a field on it. */
    static class FakeSelected {
        final FakeRawComment raw;
        FakeSelected(FakeRawComment raw) { this.raw = raw; }
    }

    /** Instagram's raw comment: its own getter answers the Giphy info. */
    interface FakeRawComment {
        FakeGifInfo A06();
    }

    static class FakeRawCommentImpl implements FakeRawComment {
        public FakeGifInfo A06() { return new FakeGifInfoImpl(); }
    }

    /** A user profile model, whose one URL getter must not be mistaken for a GIF. */
    interface FakeUser {
        String A07();
        String A08();
    }

    static class FakeUserImpl implements FakeUser {
        public String A07() { return "https://scontent.cdninstagram.com/v/profile.jpg"; }
        public String A08() { return "someone"; }
    }

    @Test public void findsTheGifThroughTheSelectedRawCommentField() {
        Object selected = new FakeSelected(new FakeRawCommentImpl());
        List<String> urls = CommentMedia.gifUrls(selected);
        assertEquals("https://media.giphy.com/media/abc/giphy.gif", urls.get(0));
        assertTrue(urls.contains("https://media.giphy.com/media/abc/giphy.webp"));
        assertTrue(urls.contains("https://media.giphy.com/media/abc/giphy.mp4"));
    }

    @Test public void readsTheGifInfoItself() {
        assertEquals("https://media.giphy.com/media/abc/giphy.gif",
                CommentMedia.gifUrls(new FakeGifInfoImpl()).get(0));
    }

    @Test public void doesNotMistakeAProfileForAGif() {
        assertTrue(CommentMedia.gifUrls(new FakeUserImpl()).isEmpty());
        assertNull(CommentMedia.gifInfo(new FakeUserImpl()));
    }

    @Test public void survivesCyclesAndNulls() {
        Cycle cycle = new Cycle();
        cycle.next = cycle;
        assertTrue(CommentMedia.gifUrls(cycle).isEmpty());
        assertTrue(CommentMedia.gifUrls(null).isEmpty());
    }

    @Test public void recognisesTheShapesOnly() {
        assertTrue(CommentMedia.isGifInfoModel(FakeGifInfo.class));
        assertTrue(CommentMedia.isGifInfoModel(FakeGifInfoImpl.class));
        assertFalse(CommentMedia.isGifInfoModel(FakeImages.class));
        assertFalse(CommentMedia.isGifInfoModel(FakeRendition.class));
        assertFalse(CommentMedia.isGifInfoModel(FakeUser.class));
    }

}
