package io.github.somilkhan.instaeclipse2.mods.media;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Method;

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

    // ── obfuscated Giphy schema extraction ────────────────────────────────────

    interface CommentGiphyMediaInfoIntf {}

    public static class GiphyImages {
        public String url() { return "https://media.giphy.com/media/abc/giphy.gif"; }
        public String page() { return "https://example.com/page"; }
    }

    public static class GiphyInfoImpl implements CommentGiphyMediaInfoIntf {
        public GiphyImages images = new GiphyImages();
        public String notMedia = "hello";
    }

    static class PlainObject {
        String name = "someone";
    }

    @Test public void recognisesGiphyMediaInfoThroughItsInterface() {
        assertTrue(CommentMedia.isGiphyMediaInfo(GiphyInfoImpl.class));
        assertFalse(CommentMedia.isGiphyMediaInfo(PlainObject.class));
    }

    @Test public void collectsMediaUrlsFromObfuscatedGettersAndFields() {
        List<String> urls = CommentMedia.collectMediaUrls(new GiphyInfoImpl(), 3);
        assertEquals(List.of("https://media.giphy.com/media/abc/giphy.gif"), urls);
    }

    @Test public void collectionIsBoundedAndDeduplicated() {
        GiphyInfoImpl info = new GiphyInfoImpl();
        List<String> urls = CommentMedia.collectMediaUrls(info, 0); // depth 0: root getters only, no nested images
        assertTrue(urls.isEmpty());
        assertTrue(CommentMedia.collectMediaUrls(null, 3).isEmpty());
    }
}
