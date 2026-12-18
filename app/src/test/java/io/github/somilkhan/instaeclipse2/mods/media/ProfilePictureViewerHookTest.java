package io.github.somilkhan.instaeclipse2.mods.media;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/** Pure-JVM tests for the profile picture viewer's sampling, URL, size and account logic. */
public class ProfilePictureViewerHookTest {

    @Test
    public void keepsSmallPicturesAtFullSize() {
        assertEquals(1, ProfilePictureViewerHook.sampleSize(1080, 1080, ProfilePictureViewerHook.MAX_SIDE));
        assertEquals(1, ProfilePictureViewerHook.sampleSize(4096, 100, ProfilePictureViewerHook.MAX_SIDE));
        assertEquals(1, ProfilePictureViewerHook.sampleSize(0, 0, ProfilePictureViewerHook.MAX_SIDE));
    }

    @Test
    public void halvesUntilTheLongerSideFits() {
        assertEquals(2, ProfilePictureViewerHook.sampleSize(4097, 100, ProfilePictureViewerHook.MAX_SIDE));
        assertEquals(2, ProfilePictureViewerHook.sampleSize(8000, 4000, ProfilePictureViewerHook.MAX_SIDE));
        assertEquals(4, ProfilePictureViewerHook.sampleSize(100, 16384, ProfilePictureViewerHook.MAX_SIDE));
        assertEquals(8, ProfilePictureViewerHook.sampleSize(16385, 16385, ProfilePictureViewerHook.MAX_SIDE));
    }

    @Test
    public void neverLoopsForeverWithoutALimit() {
        assertEquals(1, ProfilePictureViewerHook.sampleSize(8000, 8000, 0));
    }

    @Test
    public void acceptsOnlyHttpAddresses() {
        assertEquals("https://cdn.example/photo.jpg",
                ProfilePictureViewerHook.usableUrl("  https://cdn.example/photo.jpg  "));
        assertEquals("http://cdn.example/photo.jpg",
                ProfilePictureViewerHook.usableUrl("http://cdn.example/photo.jpg"));
        assertEquals("HTTPS://cdn.example/photo.jpg",
                ProfilePictureViewerHook.usableUrl("HTTPS://cdn.example/photo.jpg"));
    }

    @Test
    public void rejectsEverythingElseAsAnAddress() {
        assertNull(ProfilePictureViewerHook.usableUrl(null));
        assertNull(ProfilePictureViewerHook.usableUrl(""));
        assertNull(ProfilePictureViewerHook.usableUrl("cdn.example/photo.jpg"));
        assertNull(ProfilePictureViewerHook.usableUrl("ftp://cdn.example/photo.jpg"));
        assertNull(ProfilePictureViewerHook.usableUrl("javascript:alert(1)"));
    }

    @Test
    public void readsAStreamUpToTheLimit() throws Exception {
        byte[] payload = "picture bytes".getBytes(StandardCharsets.US_ASCII);
        assertArrayEquals(payload,
                ProfilePictureViewerHook.readAtMost(new ByteArrayInputStream(payload), payload.length));
        assertArrayEquals(payload,
                ProfilePictureViewerHook.readAtMost(new ByteArrayInputStream(payload), payload.length + 1L));
        assertArrayEquals(new byte[0],
                ProfilePictureViewerHook.readAtMost(new ByteArrayInputStream(new byte[0]), 10));
    }

    @Test
    public void refusesAStreamPastTheLimit() throws Exception {
        byte[] payload = new byte[11];
        assertNull(ProfilePictureViewerHook.readAtMost(new ByteArrayInputStream(payload), 10));
    }

    @Test
    public void readsAccountNamesFromTitles() {
        assertEquals("alice", ProfilePictureViewerHook.accountFromTitle("alice"));
        assertEquals("alice", ProfilePictureViewerHook.accountFromTitle("  @alice  "));
        assertEquals("a.b_c1", ProfilePictureViewerHook.accountFromTitle("a.b_c1"));
    }

    @Test
    public void rejectsTitlesThatAreNotAccountNames() {
        assertNull(ProfilePictureViewerHook.accountFromTitle(null));
        assertNull(ProfilePictureViewerHook.accountFromTitle(""));
        assertNull(ProfilePictureViewerHook.accountFromTitle("12345"));
        assertNull(ProfilePictureViewerHook.accountFromTitle("Alice Smith"));
        assertNull(ProfilePictureViewerHook.accountFromTitle("a".repeat(31)));
    }
}
