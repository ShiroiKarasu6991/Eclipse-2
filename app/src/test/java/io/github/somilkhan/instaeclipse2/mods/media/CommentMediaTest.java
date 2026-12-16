package io.github.somilkhan.instaeclipse2.mods.media;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertEquals;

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
}
