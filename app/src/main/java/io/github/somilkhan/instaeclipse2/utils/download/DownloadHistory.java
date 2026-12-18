package io.github.somilkhan.instaeclipse2.utils.download;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

/**
 * What the downloader saved, kept as a small line-per-download file so the companion app can show
 * it (how many, when, what) and clear it. One line holds the media's key, when it was saved, its
 * kind, size, file name, owner, MIME type and where it went; a tab or line break inside a value is
 * flattened to a space so a value can never split its line.
 *
 * <p>The newest entry replaces an older one with the same key and moves to the end, and the list
 * keeps at most {@link #MAX_ENTRIES}, the oldest going first. A damaged line is skipped, never a
 * reason to lose the rest of the file, and the file is rewritten beside itself and moved into
 * place once it has grown well past the list. Every read and write is short and bounded; the
 * companion list does the work off its main thread.
 *
 * <p>Only files are touched here, no Android, so the logic is unit-tested on the JVM; callers
 * pass {@link #fileIn(File)} of their files directory.
 */
public final class DownloadHistory {

    /** How many downloads are remembered; the oldest goes first. */
    public static final int MAX_ENTRIES = 500;

    static final String DIRECTORY = "download-history";
    static final String FILE = "history.tsv";

    /** The longest line kept. A real line is a few hundred characters; a longer one is damage. */
    static final int MAX_LINE_CHARS = 2048;

    // Field caps keep every text value (and so every line) short and displayable.
    static final int KEY_LIMIT = 512;
    static final int NAME_LIMIT = 255;
    static final int OWNER_LIMIT = 128;
    static final int MIME_LIMIT = 128;
    static final int LOCATION_LIMIT = 512;

    /** Lines read at most, so a damaged or swollen file can never hold a read up for long. */
    private static final int MAX_LINES_READ = 4 * MAX_ENTRIES;

    private static final Object LOCK = new Object();
    private static final String SAVED = "+";
    private static final int FIELDS = 9;

    /** What a download kept: the media's kind, one letter each on its line. */
    public enum Kind {
        PHOTO('p'), VIDEO('v'), AUDIO('a'), OTHER('o');

        final char code;

        Kind(char code) {
            this.code = code;
        }

        /** The kind a MIME type names; {@link #OTHER} when it names none. */
        public static Kind ofMime(String mime) {
            if (mime == null) return OTHER;
            String type = mime.trim().toLowerCase(Locale.ROOT);
            if (type.startsWith("image/")) return PHOTO;
            if (type.startsWith("video/")) return VIDEO;
            if (type.startsWith("audio/")) return AUDIO;
            return OTHER;
        }

        static Kind ofCode(char code) {
            for (Kind kind : values()) {
                if (kind.code == code) return kind;
            }
            return null;
        }
    }

    /** One remembered download. Its text values never hold a tab or a line break. */
    public static final class Entry {
        /** What makes the entry unique: the media's id when known, else its file name. */
        public final String key;
        public final String filename;
        public final String owner;
        public final String mime;
        public final String location;
        public final Kind kind;
        public final long bytes;
        public final long savedAt;

        public Entry(String key, String filename, String owner, String mime, String location,
                long bytes, long savedAt) {
            this(key(key, filename), capped(filename, NAME_LIMIT), capped(owner, OWNER_LIMIT),
                    capped(mime, MIME_LIMIT), capped(location, LOCATION_LIMIT), Kind.ofMime(mime),
                    Math.max(0, bytes), Math.max(0, savedAt));
        }

        private Entry(String key, String filename, String owner, String mime, String location,
                Kind kind, long bytes, long savedAt) {
            this.key = capped(key, KEY_LIMIT);
            this.filename = capped(filename, NAME_LIMIT);
            this.owner = capped(owner, OWNER_LIMIT);
            this.mime = capped(mime, MIME_LIMIT);
            this.location = capped(location, LOCATION_LIMIT);
            this.kind = kind;
            this.bytes = Math.max(0, bytes);
            this.savedAt = Math.max(0, savedAt);
        }
    }

    private DownloadHistory() {
    }

    /** The history file inside a files directory; the folder is made on the first write. */
    public static File fileIn(File filesDir) {
        return new File(new File(filesDir, DIRECTORY), FILE);
    }

    /** The remembered downloads, newest first. An absent or damaged file gives what it held. */
    public static List<Entry> list(File file) {
        return list(file, MAX_ENTRIES);
    }

    static List<Entry> list(File file, int max) {
        synchronized (LOCK) {
            ArrayList<Entry> entries = new ArrayList<>(read(file, max).entries.values());
            Collections.reverse(entries);
            return entries;
        }
    }

    /** How many downloads are remembered. */
    public static int count(File file) {
        return count(file, MAX_ENTRIES);
    }

    static int count(File file, int max) {
        synchronized (LOCK) {
            return read(file, max).entries.size();
        }
    }

    /** Forgets every remembered download and deletes the file; true when it is gone. */
    public static boolean clear(File file) {
        if (file == null) return false;
        synchronized (LOCK) {
            File work = new File(file.getPath() + ".tmp");
            //noinspection ResultOfMethodCallIgnored
            if (work.exists()) work.delete();
            //noinspection ResultOfMethodCallIgnored
            return !file.exists() || file.delete();
        }
    }

    /** Remembers one download, replacing an older entry with the same key. */
    public static void add(File file, Entry entry) throws IOException {
        add(file, entry, MAX_ENTRIES);
    }

    static void add(File file, Entry entry, int max) throws IOException {
        if (file == null || entry == null || max < 1) return;
        synchronized (LOCK) {
            Read read = read(file, max);
            read.entries.remove(entry.key);
            read.entries.put(entry.key, entry);
            trim(read.entries, max);
            if (read.lines + 1 > 2 * max) rewrite(file, read.entries);
            else append(file, line(entry));
        }
    }

    // ---------------------------------------------------------------- the file

    /** A read file: its entries oldest first, and how many lines were read (damage included). */
    private static final class Read {
        final LinkedHashMap<String, Entry> entries = new LinkedHashMap<>();
        int lines;
    }

    /**
     * Reads the file once, within {@link #MAX_LINES_READ} and {@link #MAX_LINE_CHARS}, keeping
     * everything good it found even when a line or the end of the read is damaged.
     */
    private static Read read(File file, int max) {
        Read read = new Read();
        if (file == null || !file.isFile()) return read;
        try (BufferedReader in = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            Lines lines = new Lines(in);
            String line;
            while (read.lines < MAX_LINES_READ && (line = lines.next()) != null) {
                read.lines++;
                Entry entry = parse(line);
                if (entry == null) continue;
                read.entries.remove(entry.key);
                read.entries.put(entry.key, entry);
            }
            // A skipped line or a cut-short tail: write the file afresh at the next save.
            if (lines.damaged) read.lines = Math.max(read.lines, 2 * max);
            trim(read.entries, max);
        } catch (IOException | RuntimeException damaged) {
            // Keep what was read before the damage; the next write rewrites the file.
        }
        return read;
    }

    /**
     * The file's lines, read within {@link #MAX_LINE_CHARS} each, so a damaged file's huge line is
     * skipped as it is read instead of being held whole. A last line the file ends inside, a write
     * cut short, counts as damage too.
     */
    private static final class Lines {
        private final BufferedReader in;
        private final StringBuilder line = new StringBuilder();
        /** Whether a line was skipped or the file ended inside one. */
        boolean damaged;

        Lines(BufferedReader in) {
            this.in = in;
        }

        /** The next whole line, or null at the file's end. */
        String next() throws IOException {
            line.setLength(0);
            boolean skipping = false;
            int c;
            while ((c = in.read()) != -1) {
                if (c == '\n') {
                    if (!skipping) return line.toString();
                    damaged = true;
                    skipping = false;
                    line.setLength(0);
                } else if (!skipping) {
                    if (line.length() == MAX_LINE_CHARS) skipping = true;
                    else line.append((char) c);
                }
            }
            if (skipping || line.length() > 0) damaged = true;
            return null;
        }
    }

    /** Drops the oldest entries past {@code max}. */
    static void trim(LinkedHashMap<String, Entry> entries, int max) {
        Iterator<String> oldest = entries.keySet().iterator();
        while (entries.size() > max && oldest.hasNext()) {
            oldest.next();
            oldest.remove();
        }
    }

    private static void append(File file, String line) throws IOException {
        File folder = file.getParentFile();
        if (folder != null && !folder.isDirectory() && !folder.mkdirs() && !folder.isDirectory()) {
            throw new IOException("Cannot create the download history folder");
        }
        try (Writer out = new OutputStreamWriter(new FileOutputStream(file, true),
                StandardCharsets.UTF_8)) {
            out.write(line);
            out.write('\n');
        }
    }

    /** The whole list written beside the file, then moved into its place. */
    private static void rewrite(File file, LinkedHashMap<String, Entry> entries) throws IOException {
        File folder = file.getParentFile();
        if (folder != null && !folder.isDirectory() && !folder.mkdirs() && !folder.isDirectory()) {
            throw new IOException("Cannot create the download history folder");
        }
        File work = new File(file.getPath() + ".tmp");
        try (FileOutputStream stream = new FileOutputStream(work);
             Writer out = new OutputStreamWriter(stream, StandardCharsets.UTF_8)) {
            for (Entry entry : entries.values()) {
                out.write(line(entry));
                out.write('\n');
            }
            out.flush();
            stream.getFD().sync();
        }
        try {
            Files.move(work.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException failure) {
            //noinspection ResultOfMethodCallIgnored
            work.delete();
            throw failure;
        }
    }

    // ---------------------------------------------------------------- one line

    static String line(Entry entry) {
        return SAVED + '\t' + field(entry.key) + '\t' + entry.savedAt + '\t' + entry.kind.code + '\t'
                + entry.bytes + '\t' + field(entry.filename) + '\t' + field(entry.owner) + '\t'
                + field(entry.mime) + '\t' + field(entry.location);
    }

    /** The entry a line holds, or null for a damaged one. */
    static Entry parse(String line) {
        if (line == null) return null;
        String[] fields = line.split("\t", -1);
        if (fields.length != FIELDS || !SAVED.equals(fields[0]) || fields[1].isEmpty()) return null;
        try {
            long savedAt = Long.parseLong(fields[2]);
            Kind kind = fields[3].length() == 1 ? Kind.ofCode(fields[3].charAt(0)) : null;
            long bytes = Long.parseLong(fields[4]);
            if (kind == null || savedAt < 0 || bytes < 0) return null;
            return new Entry(fields[1], fields[5], fields[6], fields[7], fields[8], kind, bytes, savedAt);
        } catch (NumberFormatException damaged) {
            return null;
        }
    }

    /** A value as one field: no tab or line break can split the line. */
    static String field(String value) {
        if (value == null) return "";
        StringBuilder clean = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            clean.append(c == '\t' || c == '\n' || c == '\r' ? ' ' : c);
        }
        return clean.toString();
    }

    /** {@link #field} of a value, cut to {@code limit} characters. */
    static String capped(String value, int limit) {
        String clean = field(value);
        return clean.length() <= limit ? clean : clean.substring(0, limit);
    }

    private static String key(String key, String filename) {
        String clean = field(key).trim();
        if (clean.isEmpty()) clean = field(filename).trim();
        return clean.isEmpty() ? "unknown" : clean;
    }
}
