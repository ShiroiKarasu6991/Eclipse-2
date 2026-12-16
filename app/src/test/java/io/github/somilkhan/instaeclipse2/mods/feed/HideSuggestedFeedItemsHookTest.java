package io.github.somilkhan.instaeclipse2.mods.feed;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.lang.reflect.Method;
import java.util.List;

/**
 * Hide-liked {@code has_liked} getter selection: a variant returning more than one
 * candidate must pick the first valid {@code ()Boolean} on the owner instead of
 * failing the whole sub-rule; failure is reserved for zero valid candidates.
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
}
