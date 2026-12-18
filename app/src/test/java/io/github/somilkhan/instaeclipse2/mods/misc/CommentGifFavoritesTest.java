package io.github.somilkhan.instaeclipse2.mods.misc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import io.github.somilkhan.instaeclipse2.mods.misc.CommentGifFavorites.Favorite;
import io.github.somilkhan.instaeclipse2.mods.misc.CommentGifFavorites.MenuPlan;

/**
 * Favorite comment GIFs: the identity, the record format and the file store. Pure JVM (no
 * Robolectric), because the store has no Android imports - on ARM the Robolectric native helper
 * cannot load, and this must still run everywhere.
 */
public class CommentGifFavoritesTest {

    @Rule public TemporaryFolder temp = new TemporaryFolder();

    private static final String GIPHY_GIF =
            "https://media.giphy.com/media/abc123/giphy.gif";
    private static final String GIPHY_WEBP =
            "https://media.giphy.com/media/abc123/200w.webp";

    // ── Identity ───────────────────────────────────────────────────────────

    @Test public void giphyIdWinsOverRenditionPath() {
        assertEquals(CommentGifFavorites.identity(Arrays.asList(GIPHY_GIF, GIPHY_WEBP)),
                CommentGifFavorites.identity(Arrays.asList(GIPHY_WEBP)));
        assertEquals("giphy abc123", CommentGifFavorites.identity(Arrays.asList(GIPHY_WEBP)));
    }

    @Test public void differentGiphyIdsAreDifferentFavorites() {
        assertNotEquals(
                CommentGifFavorites.identity(Arrays.asList("https://media.giphy.com/media/one/giphy.gif")),
                CommentGifFavorites.identity(Arrays.asList("https://media.giphy.com/media/two/giphy.gif")));
    }

    @Test public void cdnPathIgnoresSignedQuery() {
        String a = "https://scontent.cdninstagram.com/v/t51/comment.gif?stp=one&_nc=aaa";
        String b = "https://scontent.cdninstagram.com/v/t51/comment.gif?stp=two&_nc=bbb";
        assertEquals(CommentGifFavorites.identity(Arrays.asList(a)),
                CommentGifFavorites.identity(Arrays.asList(b)));
        assertEquals("path /v/t51/comment.gif", CommentGifFavorites.identity(Arrays.asList(a)));
    }

    @Test public void addressIsTheLastResort() {
        assertEquals("address https://example.com",
                CommentGifFavorites.identity(Arrays.asList("https://example.com")));
    }

    @Test public void identityOfNothingIsNotEmpty() {
        assertFalse(CommentGifFavorites.identity(new ArrayList<>()).isEmpty());
        assertFalse(CommentGifFavorites.identity(null).isEmpty());
    }

    // ── Key ────────────────────────────────────────────────────────────────

    @Test public void keyIsStableSha256Hex() {
        String key = CommentGifFavorites.key("giphy abc123");
        assertEquals(64, key.length());
        assertTrue(key.matches("[0-9a-f]{64}"));
        assertEquals(key, CommentGifFavorites.key("giphy abc123"));
        assertNotEquals(key, CommentGifFavorites.key("giphy other"));
    }

    // ── Candidate ──────────────────────────────────────────────────────────

    @Test public void candidateKeepsOnlyHttpAddressesWithoutRepeats() {
        Favorite candidate = CommentGifFavorites.candidate("  My GIF ",
                Arrays.asList(GIPHY_GIF, GIPHY_GIF, "ftp://nope", "", null, GIPHY_WEBP), 7L);
        assertEquals(Arrays.asList(GIPHY_GIF, GIPHY_WEBP), candidate.addresses);
        assertEquals("My GIF", candidate.name);
        assertEquals(7L, candidate.added);
        assertEquals(CommentGifFavorites.key("giphy abc123"), candidate.key);
    }

    @Test public void candidateWithoutAddressesIsNull() {
        assertNull(CommentGifFavorites.candidate("x", Arrays.asList("not a url"), 1L));
        assertNull(CommentGifFavorites.candidate("x", null, 1L));
    }

    @Test public void blankNameIsNoName() {
        assertNull(CommentGifFavorites.candidate("   ", Arrays.asList(GIPHY_GIF), 1L).name);
    }

    // ── Record format ──────────────────────────────────────────────────────

    @Test public void recordRoundTripsAwkwardText() {
        String name = "line one\nline two \\ back";
        Favorite favorite = CommentGifFavorites.candidate(name, Arrays.asList(GIPHY_GIF), 42L);
        Favorite read = CommentGifFavorites.decode(favorite.key, CommentGifFavorites.encode(favorite));
        assertEquals(favorite.key, read.key);
        assertEquals(name, read.name);
        assertEquals(42L, read.added);
        assertEquals(favorite.addresses, read.addresses);
    }

    @Test public void foreignOrEmptyRecordDoesNotRead() {
        assertNull(CommentGifFavorites.decode("0".repeat(64), "not ours"));
        assertNull(CommentGifFavorites.decode("0".repeat(64), "v1\nname=x\nadded=1\n"));
        assertNull(CommentGifFavorites.decode("0".repeat(64), null));
    }

    // ── Store ──────────────────────────────────────────────────────────────

    @Test public void addListRemove() throws Exception {
        File folder = temp.newFolder("favorites");
        Favorite older = CommentGifFavorites.candidate("older", Arrays.asList(GIPHY_GIF), 10L);
        Favorite newer = CommentGifFavorites.candidate("newer",
                Arrays.asList("https://example.com/new.gif"), 20L);

        assertTrue(CommentGifFavorites.add(folder, older));
        assertTrue(CommentGifFavorites.add(folder, newer));
        assertEquals(2, CommentGifFavorites.count(folder));
        assertTrue(CommentGifFavorites.has(folder, older.key));

        List<Favorite> kept = CommentGifFavorites.list(folder);
        assertEquals(2, kept.size());
        assertEquals("newest first", newer.key, kept.get(0).key);
        assertEquals("older", kept.get(1).name);

        assertTrue(CommentGifFavorites.remove(folder, older.key));
        assertFalse(CommentGifFavorites.has(folder, older.key));
        assertEquals(1, CommentGifFavorites.list(folder).size());
        assertFalse(CommentGifFavorites.remove(folder, older.key));
    }

    @Test public void atMostMostAreKept() throws Exception {
        File folder = temp.newFolder("full");
        for (int i = 0; i < CommentGifFavorites.MOST; i++) {
            Favorite favorite = CommentGifFavorites.candidate("gif " + i,
                    Arrays.asList("https://example.com/" + i + ".gif"), i);
            assertTrue("favorite " + i, CommentGifFavorites.add(folder, favorite));
        }
        Favorite extra = CommentGifFavorites.candidate("extra",
                Arrays.asList("https://example.com/extra.gif"), 999L);
        assertFalse(CommentGifFavorites.add(folder, extra));
        assertEquals(CommentGifFavorites.MOST, CommentGifFavorites.count(folder));

        // An already kept GIF can be refreshed even when the list is full.
        Favorite kept = CommentGifFavorites.candidate("gif 0",
                Arrays.asList("https://example.com/0.gif"), 1000L);
        assertTrue(CommentGifFavorites.add(folder, kept));
        assertEquals(CommentGifFavorites.MOST, CommentGifFavorites.count(folder));
    }

    @Test public void corruptRecordIsSkipped() throws Exception {
        File folder = temp.newFolder("corrupt");
        Favorite good = CommentGifFavorites.candidate("good", Arrays.asList(GIPHY_GIF), 1L);
        assertTrue(CommentGifFavorites.add(folder, good));
        Files.write(new File(folder, "0".repeat(64) + CommentGifFavorites.RECORD).toPath(),
                "garbage".getBytes(StandardCharsets.UTF_8));

        List<Favorite> kept = CommentGifFavorites.list(folder);
        assertEquals(1, kept.size());
        assertEquals(good.key, kept.get(0).key);
        assertEquals(2, CommentGifFavorites.count(folder));
    }

    @Test public void oddKeysCannotReachOutsideTheFolder() {
        File folder = temp.getRoot();
        assertFalse(CommentGifFavorites.has(folder, "../escape"));
        assertFalse(CommentGifFavorites.remove(folder, "../escape"));
        assertFalse(CommentGifFavorites.has(folder, null));
    }

    // ── Menu plan ──────────────────────────────────────────────────────────

    @Test public void gifMediaGetsAFavoriteRow() throws Exception {
        File folder = temp.newFolder("plan");
        MenuPlan plan = CommentGifFavorites.plan(folder, Arrays.asList(GIPHY_GIF));
        assertEquals(CommentGifFavorites.key("giphy abc123"), plan.candidateKey);
        assertFalse(plan.favorite);
        assertEquals(0, plan.kept);
    }

    @Test public void photoMediaGetsNoFavoriteRow() throws Exception {
        File folder = temp.newFolder("photo");
        MenuPlan plan = CommentGifFavorites.plan(folder,
                Arrays.asList("https://scontent.cdninstagram.com/v/t51/photo.jpg"));
        assertNull(plan.candidateKey);
    }

    @Test public void anExistingFavoriteIsMarkedAndCounted() throws Exception {
        File folder = temp.newFolder("marked");
        assertTrue(CommentGifFavorites.add(folder,
                CommentGifFavorites.candidate(null, Arrays.asList(GIPHY_GIF), 1L)));
        MenuPlan plan = CommentGifFavorites.plan(folder, Arrays.asList(GIPHY_WEBP));
        assertEquals(CommentGifFavorites.key("giphy abc123"), plan.candidateKey);
        assertTrue(plan.favorite);
        assertEquals(1, plan.kept);
    }

    // ── Display ───────────────────────────────────────────────────────────

    @Test public void displayNameFallsBackToTheFile() {
        Favorite named = CommentGifFavorites.candidate("Party", Arrays.asList(GIPHY_GIF), 1L);
        Favorite unnamed = CommentGifFavorites.candidate(null, Arrays.asList(GIPHY_GIF), 1L);
        assertEquals("Party", CommentGifFavorites.displayName(named));
        assertEquals("giphy.gif", CommentGifFavorites.displayName(unnamed));
        assertEquals("GIF", CommentGifFavorites.displayName(null));
    }

    @Test public void gifDetection() {
        assertTrue(CommentGifFavorites.isGif(GIPHY_GIF));
        assertTrue(CommentGifFavorites.isGif("https://example.com/a.gif?x=1"));
        assertFalse(CommentGifFavorites.isGif("https://example.com/a.jpg"));
        assertFalse(CommentGifFavorites.isGif(null));
    }
}
