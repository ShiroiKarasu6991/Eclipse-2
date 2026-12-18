package io.github.somilkhan.instaeclipse2.utils.download;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * Download history file logic: what is kept, in what order, how damaged lines and values are
 * handled, and when the file is rewritten. Pure JVM, no Android.
 */
public class DownloadHistoryTest {

    private File dir;
    private File file;

    @Before
    public void setUp() throws Exception {
        dir = Files.createTempDirectory("download-history").toFile();
        file = DownloadHistory.fileIn(dir);
    }

    @After
    public void tearDown() {
        DownloadHistory.clear(file);
        //noinspection ResultOfMethodCallIgnored
        dir.delete();
    }

    @Test
    public void remembersNewestFirst() throws Exception {
        DownloadHistory.add(file, entry("a", "a.jpg", 1_000));
        DownloadHistory.add(file, entry("b", "b.mp4", 2_000));
        List<DownloadHistory.Entry> entries = DownloadHistory.list(file);
        assertEquals(2, entries.size());
        assertEquals("b", entries.get(0).key);
        assertEquals("a", entries.get(1).key);
        assertEquals(2, DownloadHistory.count(file));
    }

    @Test
    public void missingFileIsEmpty() {
        assertTrue(DownloadHistory.list(file).isEmpty());
        assertEquals(0, DownloadHistory.count(file));
    }

    @Test
    public void sameKeyReplacesAndMovesToNewest() throws Exception {
        DownloadHistory.add(file, entry("id", "first.jpg", 1_000));
        DownloadHistory.add(file, entry("other", "other.jpg", 2_000));
        DownloadHistory.add(file, entry("id", "second.jpg", 3_000));
        List<DownloadHistory.Entry> entries = DownloadHistory.list(file);
        assertEquals(2, entries.size());
        assertEquals("id", entries.get(0).key);
        assertEquals("second.jpg", entries.get(0).filename);
    }

    @Test
    public void tabsAndLineBreaksAreFlattened() throws Exception {
        DownloadHistory.add(file, new DownloadHistory.Entry("k\t1", "a\tb\nc", "own\rer",
                "image/jpeg", "Download/Eclipse2", 10, 1_000));
        DownloadHistory.Entry entry = DownloadHistory.list(file).get(0);
        assertEquals("k 1", entry.key);
        assertEquals("a b c", entry.filename);
        assertEquals("own er", entry.owner);
        // The flattened values survive a re-read: one value can never split its line.
        assertEquals(1, DownloadHistory.count(file));
    }

    @Test
    public void damagedLinesAreSkippedNotTheRest() throws Exception {
        write(DownloadHistory.line(entry("good", "good.jpg", 1_000)) + "\n"
                + "garbage\n"
                + "+\ttoo\tshort\n"
                + "+\tbad\tnotANumber\tp\t1\tx\t\t\t\n"
                + "+\tbadKind\t1\tz\t1\tx\t\t\t\n"
                + DownloadHistory.line(entry("also", "also.mp4", 2_000)) + "\n");
        List<DownloadHistory.Entry> entries = DownloadHistory.list(file);
        assertEquals(2, entries.size());
        assertEquals("also", entries.get(0).key);
        assertEquals("good", entries.get(1).key);
    }

    @Test
    public void overlongLinesAreSkipped() throws Exception {
        StringBuilder huge = new StringBuilder();
        for (int i = 0; i < DownloadHistory.MAX_LINE_CHARS + 1; i++) huge.append('x');
        write(huge + "\n" + DownloadHistory.line(entry("kept", "kept.jpg", 1_000)) + "\n");
        List<DownloadHistory.Entry> entries = DownloadHistory.list(file);
        assertEquals(1, entries.size());
        assertEquals("kept", entries.get(0).key);
    }

    @Test
    public void keepsTheCapDroppingOldest() throws Exception {
        for (int i = 1; i <= 6; i++) DownloadHistory.add(file, entry("k" + i, i + ".jpg", i), 3);
        List<DownloadHistory.Entry> entries = DownloadHistory.list(file, 3);
        assertEquals(3, entries.size());
        assertEquals("k6", entries.get(0).key);
        assertEquals("k5", entries.get(1).key);
        assertEquals("k4", entries.get(2).key);
    }

    @Test
    public void rewritesOnceTheFileGrowsPastTheList() throws Exception {
        // max 2: the file is rewritten when a write would take lines past 4, so 6 adds exercise it.
        for (int i = 1; i <= 6; i++) DownloadHistory.add(file, entry("k" + i, i + ".jpg", i), 2);
        List<DownloadHistory.Entry> entries = DownloadHistory.list(file, 2);
        assertEquals(2, entries.size());
        assertEquals("k6", entries.get(0).key);
        assertEquals("k5", entries.get(1).key);
        // The rewrite left no temp file and a readable file.
        assertFalse(new File(file.getPath() + ".tmp").exists());
    }

    @Test
    public void clearDeletesTheFile() throws Exception {
        DownloadHistory.add(file, entry("a", "a.jpg", 1_000));
        assertTrue(file.isFile());
        assertTrue(DownloadHistory.clear(file));
        assertFalse(file.exists());
        assertTrue(DownloadHistory.list(file).isEmpty());
        assertTrue("clearing again is still clear", DownloadHistory.clear(file));
    }

    @Test
    public void lineRoundTripsEveryField() {
        DownloadHistory.Entry entry = new DownloadHistory.Entry("id", "clip.mp4", "owner",
                "video/mp4", "content://media/1", 1234, 9_000);
        DownloadHistory.Entry parsed = DownloadHistory.parse(DownloadHistory.line(entry));
        assertNotNull(parsed);
        assertEquals(entry.key, parsed.key);
        assertEquals(entry.filename, parsed.filename);
        assertEquals(entry.owner, parsed.owner);
        assertEquals(entry.mime, parsed.mime);
        assertEquals(entry.location, parsed.location);
        assertEquals(entry.kind, parsed.kind);
        assertEquals(entry.bytes, parsed.bytes);
        assertEquals(entry.savedAt, parsed.savedAt);
    }

    @Test
    public void malformedLinesDoNotParse() {
        assertNull(DownloadHistory.parse(null));
        assertNull(DownloadHistory.parse(""));
        assertNull(DownloadHistory.parse("+\tkey\t1\tp\t1\tname\towner\tmime"));
        assertNull(DownloadHistory.parse("-\tkey\t1\tp\t1\tname\towner\tmime\tplace"));
        assertNull(DownloadHistory.parse("+\t\t1\tp\t1\tname\towner\tmime\tplace"));
        assertNull(DownloadHistory.parse("+\tkey\t-1\tp\t1\tname\towner\tmime\tplace"));
        assertNull(DownloadHistory.parse("+\tkey\t1\tp\t-1\tname\towner\tmime\tplace"));
    }

    @Test
    public void kindFromMime() {
        assertEquals(DownloadHistory.Kind.PHOTO, DownloadHistory.Kind.ofMime("image/jpeg"));
        assertEquals(DownloadHistory.Kind.VIDEO, DownloadHistory.Kind.ofMime("video/mp4"));
        assertEquals(DownloadHistory.Kind.AUDIO, DownloadHistory.Kind.ofMime("audio/mp4"));
        assertEquals(DownloadHistory.Kind.OTHER, DownloadHistory.Kind.ofMime("application/zip"));
        assertEquals(DownloadHistory.Kind.OTHER, DownloadHistory.Kind.ofMime(null));
        assertEquals(DownloadHistory.Kind.OTHER, DownloadHistory.Kind.ofMime(""));
    }

    @Test
    public void trimKeepsTheNewest() {
        LinkedHashMap<String, DownloadHistory.Entry> entries = new LinkedHashMap<>();
        for (int i = 1; i <= 5; i++) entries.put("k" + i, entry("k" + i, i + ".jpg", i));
        DownloadHistory.trim(entries, 3);
        assertEquals(3, entries.size());
        assertFalse(entries.containsKey("k1"));
        assertFalse(entries.containsKey("k2"));
        assertTrue(entries.containsKey("k5"));
    }

    @Test
    public void keyFallsBackToTheFilenameThenUnknown() {
        assertEquals("file.jpg", new DownloadHistory.Entry(null, "file.jpg", null, null, null, 0, 0).key);
        assertEquals("file.jpg", new DownloadHistory.Entry("  ", "file.jpg", null, null, null, 0, 0).key);
        assertEquals("unknown", new DownloadHistory.Entry(null, null, null, null, null, 0, 0).key);
    }

    @Test
    public void longValuesAreCappedSoLinesStayReadable() throws Exception {
        StringBuilder huge = new StringBuilder();
        for (int i = 0; i < 5_000; i++) huge.append('y');
        DownloadHistory.add(file, new DownloadHistory.Entry(huge.toString(), huge.toString(),
                huge.toString(), "image/jpeg", huge.toString(), 1, 1_000));
        assertEquals(1, DownloadHistory.count(file));
        DownloadHistory.Entry back = DownloadHistory.list(file).get(0);
        assertEquals(DownloadHistory.KEY_LIMIT, back.key.length());
        assertEquals(DownloadHistory.NAME_LIMIT, back.filename.length());
        assertEquals(DownloadHistory.OWNER_LIMIT, back.owner.length());
        assertEquals(DownloadHistory.LOCATION_LIMIT, back.location.length());
    }

    private static DownloadHistory.Entry entry(String key, String filename, long savedAt) {
        return new DownloadHistory.Entry(key, filename, "owner", "image/jpeg", "Download/Eclipse2", 10, savedAt);
    }

    private void write(String content) throws Exception {
        File folder = file.getParentFile();
        assertNotNull(folder);
        //noinspection ResultOfMethodCallIgnored
        folder.mkdirs();
        try (FileOutputStream out = new FileOutputStream(file, true)) {
            out.write(content.getBytes(StandardCharsets.UTF_8));
        }
    }
}
