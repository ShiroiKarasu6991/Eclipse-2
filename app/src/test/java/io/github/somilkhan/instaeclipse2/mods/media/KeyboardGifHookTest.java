package io.github.somilkhan.instaeclipse2.mods.media;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;

/** Pure-logic checks for {@link KeyboardGifHook}: no Android framework needed. */
public class KeyboardGifHookTest {

    @Rule
    public TemporaryFolder temporary = new TemporaryFolder();

    @Before
    @After
    public void clearQueue() {
        KeyboardGifHook.resetForTest();
    }

    @Test
    public void featureIsOffUntilItIsWired() {
        assertFalse(KeyboardGifHook.featureFlagValue());
    }

    @Test
    public void onlyRealGifDataIsAccepted() {
        byte[] gif87 = {'G', 'I', 'F', '8', '7', 'a', 0};
        byte[] gif89 = {'G', 'I', 'F', '8', '9', 'a', 0};
        byte[] webp = {'R', 'I', 'F', 'F', 0, 0, 0};
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0, 0, 0};
        assertTrue(KeyboardGifHook.isGifData(gif87));
        assertTrue(KeyboardGifHook.isGifData(gif89));
        assertFalse(KeyboardGifHook.isGifData(webp));
        assertFalse(KeyboardGifHook.isGifData(png));
        assertFalse(KeyboardGifHook.isGifData(new byte[]{'G', 'I', 'F'}));
        assertFalse(KeyboardGifHook.isGifData(null));
    }

    @Test
    public void mimeMustBeGif() {
        assertTrue(KeyboardGifHook.isGifMime("image/gif"));
        assertFalse(KeyboardGifHook.isGifMime("image/webp"));
        assertFalse(KeyboardGifHook.isGifMime(null));
    }

    @Test
    public void writeGifKeepsTheBytesAndRefusesOtherFormats() throws Exception {
        byte[] data = {'G', 'I', 'F', '8', '9', 'a', 1, 2, 3};
        File file = KeyboardGifHook.writeGif(temporary.getRoot(), data);
        assertNotNull(file);
        assertTrue(file.getName().startsWith(KeyboardGifHook.GIF_PREFIX));
        assertTrue(file.getName().endsWith(KeyboardGifHook.GIF_SUFFIX));
        assertArrayEquals(data, Files.readAllBytes(file.toPath()));

        assertNull(KeyboardGifHook.writeGif(temporary.getRoot(), new byte[]{'P', 'N', 'G'}));
        assertNull(KeyboardGifHook.writeGif(null, data));
    }

    @Test
    public void queueKeepsOnlyTheNewestFiles() throws Exception {
        File first = temporary.newFile("first.gif");
        assertNull(KeyboardGifHook.enqueue(first));
        for (int i = 1; i < KeyboardGifHook.MAX_GIF_FILES; i++) {
            assertNull(KeyboardGifHook.enqueue(temporary.newFile("g" + i + ".gif")));
        }
        assertEquals(KeyboardGifHook.MAX_GIF_FILES, KeyboardGifHook.pendingCount());
        File evicted = KeyboardGifHook.enqueue(temporary.newFile("last.gif"));
        assertSame(first, evicted);
        assertEquals(KeyboardGifHook.MAX_GIF_FILES, KeyboardGifHook.pendingCount());
    }

    @Test
    public void savedNameFindsTheGifBoundToThatBitmap() throws Exception {
        File first = temporary.newFile("one.gif");
        File second = temporary.newFile("two.gif");
        KeyboardGifHook.enqueue(first);
        KeyboardGifHook.enqueue(second);

        Object bitmapOne = new Object();
        Object bitmapTwo = new Object();
        KeyboardGifHook.bind(bitmapOne);
        KeyboardGifHook.bind(bitmapTwo);
        KeyboardGifHook.afterSave(bitmapTwo, "direct_temp_photo_2.jpg");

        // The second bitmap's name resolves to the second file, and only once.
        assertEquals(second.getPath(), KeyboardGifHook.keyboardGifPath("/cache/direct_temp_photo_2.jpg"));
        assertNull(KeyboardGifHook.keyboardGifPath("/cache/direct_temp_photo_2.jpg"));

        KeyboardGifHook.afterSave(bitmapOne, "direct_temp_photo_1.jpg");
        assertEquals(first.getPath(), KeyboardGifHook.keyboardGifPath("direct_temp_photo_1.jpg"));
    }

    @Test
    public void unknownOrNullPathsStayUntouched() throws Exception {
        KeyboardGifHook.enqueue(temporary.newFile("one.gif"));
        assertNull(KeyboardGifHook.keyboardGifPath("/cache/other.jpg"));
        assertNull(KeyboardGifHook.keyboardGifPath(null));
        assertEquals(1, KeyboardGifHook.pendingCount());
    }

    @Test
    public void pendingMediaGetsTheGifPathAndAnimatedType() {
        FakePending pending = new FakePending();
        pending.photoPath = "/cache/direct_temp_photo_9.jpg";

        assertTrue(KeyboardGifHook.swapPendingMediaFields(
                pending, "/cache/direct_temp_photo_9.jpg", "/cache/direct_temp_photo_9.gif"));
        assertEquals("/cache/direct_temp_photo_9.gif", pending.photoPath);
        assertEquals(FakeType.ANIMATED_MEDIA, pending.type);
    }

    @Test
    public void pendingMediaIsLeftAloneWhenThePathDoesNotMatch() {
        FakePending pending = new FakePending();
        pending.photoPath = "/cache/other.jpg";
        assertFalse(KeyboardGifHook.swapPendingMediaFields(pending, "/cache/wanted.jpg", "/cache/wanted.gif"));
        assertEquals("/cache/other.jpg", pending.photoPath);
        // The type is still switched when the enum field is found; only the path reports a miss.
        assertEquals(FakeType.ANIMATED_MEDIA, pending.type);
    }

    @Test
    public void endpointStringIsReplacedInAPlainField() {
        FakeRequest request = new FakeRequest();
        assertTrue(KeyboardGifHook.replaceStringField(
                request, KeyboardGifHook.ANIMATED_ENDPOINT, KeyboardGifHook.PHOTO_ENDPOINT));
        assertEquals(KeyboardGifHook.PHOTO_ENDPOINT, request.endpoint);
        assertFalse(KeyboardGifHook.replaceStringField(
                request, KeyboardGifHook.ANIMATED_ENDPOINT, KeyboardGifHook.PHOTO_ENDPOINT));
    }

    @Test
    public void fieldSearchReachesOneNestedObject() {
        Holder holder = new Holder();
        assertSame(holder.inner.token, KeyboardGifHook.findFieldValue(holder, String.class, 1));
        assertNull(KeyboardGifHook.findFieldValue(holder, Integer.class, 1));
        assertNull(KeyboardGifHook.findFieldValue(null, String.class, 1));
    }

    enum FakeType { PHOTO, ANIMATED_MEDIA }

    static final class FakePending {
        String photoPath;
        FakeType type = FakeType.PHOTO;
    }

    static final class FakeRequest {
        String endpoint = KeyboardGifHook.ANIMATED_ENDPOINT;
    }

    static final class Holder {
        final Inner inner = new Inner();
    }

    static final class Inner {
        final String token = "token";
    }
}
