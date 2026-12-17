package io.github.somilkhan.instaeclipse2.mods.misc;

import android.app.Activity;

import org.junit.Test;

import java.lang.reflect.Method;
import java.util.function.Predicate;

import static org.junit.Assert.*;

/** Pure-JVM tests for the comment photo zoom's matching, URL and fail-open logic. */
public class CommentPhotoZoomHookTest {

    public static class FakeImageUrl {
        private final String url;

        public FakeImageUrl(String url) {
            this.url = url;
        }

        public String getUrl() {
            return url;
        }
    }

    private static final Predicate<Class<?>> IS_IMAGE_URL = type -> type == FakeImageUrl.class;

    @SuppressWarnings("unused")
    static class Viewer {
        public void open(Activity activity, String id, FakeImageUrl url) {}

        public void openNoActivity(String id, FakeImageUrl url) {}

        public static void staticOpen(Activity activity, FakeImageUrl url) {}

        public FakeImageUrl notVoid(Activity activity, FakeImageUrl url) {
            return url;
        }

        public void openNoImage(Activity activity, String id) {}

        public void openImageFirst(FakeImageUrl url, Activity activity) {}
    }

    private static Method viewerMethod(String name, Class<?>... params) throws Exception {
        return Viewer.class.getMethod(name, params);
    }

    @Test
    public void matchesViewerOpenShapeAndFindsImageArgument() throws Exception {
        Method open = viewerMethod("open", Activity.class, String.class, FakeImageUrl.class);
        assertTrue(CommentPhotoZoomHook.isPhotoOpen(open, IS_IMAGE_URL));
        assertEquals(2, CommentPhotoZoomHook.imageUrlIndex(open.getParameterTypes(), IS_IMAGE_URL));
    }

    @Test
    public void rejectsEverythingButTheViewerOpenShape() throws Exception {
        assertFalse(CommentPhotoZoomHook.isPhotoOpen(null, IS_IMAGE_URL));
        assertFalse(CommentPhotoZoomHook.isPhotoOpen(
                viewerMethod("openNoActivity", String.class, FakeImageUrl.class), IS_IMAGE_URL));
        assertFalse(CommentPhotoZoomHook.isPhotoOpen(
                viewerMethod("staticOpen", Activity.class, FakeImageUrl.class), IS_IMAGE_URL));
        assertFalse(CommentPhotoZoomHook.isPhotoOpen(
                viewerMethod("notVoid", Activity.class, FakeImageUrl.class), IS_IMAGE_URL));
        assertFalse(CommentPhotoZoomHook.isPhotoOpen(
                viewerMethod("openNoImage", Activity.class, String.class), IS_IMAGE_URL));
        assertFalse(CommentPhotoZoomHook.isPhotoOpen(
                viewerMethod("openImageFirst", FakeImageUrl.class, Activity.class), IS_IMAGE_URL));
        assertEquals(-1, CommentPhotoZoomHook.imageUrlIndex(null, IS_IMAGE_URL));
        assertEquals(-1, CommentPhotoZoomHook.imageUrlIndex(new Class<?>[]{Activity.class}, IS_IMAGE_URL));
    }

    @Test
    public void readsOnlyHttpAddresses() {
        assertEquals("https://cdn.example/photo.jpg",
                CommentPhotoZoomHook.urlOf(new FakeImageUrl("https://cdn.example/photo.jpg")));
        assertNull(CommentPhotoZoomHook.urlOf(new FakeImageUrl("ftp://cdn.example/photo.jpg")));
        assertNull(CommentPhotoZoomHook.urlOf(new FakeImageUrl(null)));
        assertNull(CommentPhotoZoomHook.urlOf(null));
        assertNull(CommentPhotoZoomHook.urlOf(new Object())); // no getUrl()
    }

    @Test
    public void disabledFeatureNeverOpensTheViewer() {
        RecordingScreen screen = new RecordingScreen();
        assertEquals(0, CommentPhotoZoomHook.openingWhen(new Object(), new FakeImageUrl("https://x/1.jpg"), () -> false, screen));
        assertEquals(0, screen.opened);
    }

    @Test
    public void enabledFeatureOpensTheViewerWithTheAddress() {
        RecordingScreen screen = new RecordingScreen();
        Object activity = new Object();
        assertEquals(1, CommentPhotoZoomHook.openingWhen(activity, new FakeImageUrl("https://x/1.jpg"), () -> true, screen));
        assertEquals(1, screen.opened);
        assertSame(activity, screen.activity);
        assertEquals("https://x/1.jpg", screen.openedAddress);
    }

    @Test
    public void missingParticipantsOrAddressFallBack() {
        RecordingScreen screen = new RecordingScreen();
        assertEquals(0, CommentPhotoZoomHook.openingWhen(null, new FakeImageUrl("https://x/1.jpg"), () -> true, screen));
        assertEquals(0, CommentPhotoZoomHook.openingWhen(new Object(), null, () -> true, screen));
        screen.address = null;
        assertEquals(0, CommentPhotoZoomHook.openingWhen(new Object(), new Object(), () -> true, screen));
        screen.address = "";
        assertEquals(0, CommentPhotoZoomHook.openingWhen(new Object(), new Object(), () -> true, screen));
        assertEquals(0, screen.opened);
    }

    @Test
    public void viewerFailureFallsBackToInstagram() {
        RecordingScreen screen = new RecordingScreen();
        screen.openResult = false;
        assertEquals(0, CommentPhotoZoomHook.openingWhen(new Object(), new FakeImageUrl("https://x/1.jpg"), () -> true, screen));
    }

    @Test
    public void throwingScreenFallsBackInsteadOfBreakingTheTap() {
        RecordingScreen screen = new RecordingScreen();
        screen.failure = new IllegalStateException("boom");
        assertEquals(0, CommentPhotoZoomHook.openingWhen(new Object(), new FakeImageUrl("https://x/1.jpg"), () -> true, screen));
        RecordingScreen openFails = new RecordingScreen();
        openFails.openFailure = new IllegalStateException("boom");
        assertEquals(0, CommentPhotoZoomHook.openingWhen(new Object(), new FakeImageUrl("https://x/1.jpg"), () -> true, openFails));
    }

    /** A Screen that records what the logic asked of it; failures are opt-in. */
    static final class RecordingScreen implements CommentPhotoZoomHook.Screen {
        String address = "https://cdn.example/photo.jpg";
        boolean openResult = true;
        RuntimeException failure;
        RuntimeException openFailure;
        int opened;
        Object activity;
        String openedAddress;

        @Override
        public String address(Object imageUrl) {
            if (failure != null) throw failure;
            if (imageUrl instanceof FakeImageUrl) return ((FakeImageUrl) imageUrl).getUrl();
            return address;
        }

        @Override
        public boolean open(Object activity, String address) {
            if (openFailure != null) throw openFailure;
            opened++;
            this.activity = activity;
            this.openedAddress = address;
            return openResult;
        }
    }
}
