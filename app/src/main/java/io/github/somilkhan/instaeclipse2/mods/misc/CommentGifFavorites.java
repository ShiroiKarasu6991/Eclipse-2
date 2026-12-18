package io.github.somilkhan.instaeclipse2.mods.misc;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Favorite comment GIFs, kept in Eclipse 2's own files. Ported from HushGram's
 * {@code CommentGifFavorites} / {@code CommentGifStore}
 * (extensions/instagram/.../comment/CommentGifFavorites.java, #931), cut down to what can be
 * done safely here: the favorites themselves and the rows that add, remove and list them.
 *
 * <p>A favorite is known by the GIF's identity, not by the comment it came from, so the same
 * GIF seen in another comment is the same favorite: the Giphy id when an address is a Giphy
 * one, else Instagram's own path without its signed query, else the address itself. The record
 * keeps the display name and every address of the GIF, so a favorite can still be opened or
 * copied later. At most {@link #MOST} are kept and nothing is dropped to make room.
 *
 * <p>Pure Java on purpose (no Android imports): the file store and every decision here are
 * unit-tested on the JVM, the hook around it is not.
 */
public final class CommentGifFavorites {

    /** Folder under the host app's files directory. */
    public static final String DIRECTORY = "comment-gif-favorites";
    /** How many favorites are kept at most. */
    public static final int MOST = 100;
    static final String RECORD = ".record";

    private static final String HEADER = "v1";
    /** A record is a name and some URLs; anything bigger is not one of ours. */
    private static final long LARGEST = 1024 * 1024;

    private CommentGifFavorites() {}

    /** One kept favorite. */
    public static final class Favorite implements Comparable<Favorite> {
        public final String key;
        /** The GIF's title when Instagram exposed one, else null. */
        public final String name;
        public final List<String> addresses;
        public final long added;

        public Favorite(String key, String name, List<String> addresses, long added) {
            this.key = key;
            this.name = name;
            this.addresses = addresses;
            this.added = added;
        }

        @Override public int compareTo(Favorite other) {
            return added != other.added ? Long.compare(other.added, added) : key.compareTo(other.key);
        }
    }

    /**
     * A comment's GIF as a favorite would keep it: its key, name and addresses, or null when
     * there is no http address to keep.
     */
    public static Favorite candidate(String name, List<String> addresses, long added) {
        List<String> all = clean(addresses);
        if (all.isEmpty()) return null;
        String trimmed = name == null ? "" : name.trim();
        return new Favorite(key(identity(all)), trimmed.isEmpty() ? null : trimmed, all, added);
    }

    /**
     * What makes two GIFs the same favorite: the Giphy id in a Giphy address, else the path of
     * the first address without its signed query, else the address itself.
     */
    public static String identity(List<String> addresses) {
        List<String> all = clean(addresses);
        for (String address : all) {
            String id = giphyId(address);
            if (id != null) return "giphy " + id;
        }
        for (String address : all) {
            String path = pathOf(address);
            if (path != null && !path.isEmpty()) return "path " + path;
        }
        return "address " + (all.isEmpty() ? "" : all.get(0));
    }

    /** The Giphy id in {@code address} when it is a Giphy media URL, else null. */
    static String giphyId(String address) {
        try {
            URI uri = URI.create(address);
            String host = uri.getHost();
            if (host == null) return null;
            host = host.toLowerCase(Locale.ROOT);
            if (!host.equals("giphy.com") && !host.endsWith(".giphy.com")) return null;
            String path = uri.getPath();
            if (path == null) return null;
            String[] segments = path.split("/");
            for (int i = 0; i + 1 < segments.length; i++) {
                if ("media".equals(segments[i]) && !segments[i + 1].isEmpty()) {
                    return segments[i + 1];
                }
            }
        } catch (RuntimeException ignored) {
            // not a URI: no id from it
        }
        return null;
    }

    /** {@code address}'s path, query and fragment dropped, or null when it has none. */
    static String pathOf(String address) {
        if (address == null) return null;
        try {
            String path = URI.create(address).getPath();
            if (path != null) return path;
        } catch (RuntimeException ignored) {
            // fall through to the plain split
        }
        int cut = address.indexOf('?');
        if (cut < 0) cut = address.indexOf('#');
        String path = cut < 0 ? address : address.substring(0, cut);
        int scheme = path.indexOf("://");
        if (scheme >= 0) {
            int slash = path.indexOf('/', scheme + 3);
            path = slash < 0 ? "" : path.substring(slash);
        }
        return path;
    }

    /** {@link #identity}'s SHA-256 as hex, a file name with nothing of the GIF in it. */
    public static String key(String identity) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(identity.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                hex.append(Character.forDigit((b >> 4) & 0xF, 16))
                        .append(Character.forDigit(b & 0xF, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException missing) {
            throw new IllegalStateException(missing);
        }
    }

    /** A GIF address: a Giphy one or a {@code .gif} path. */
    public static boolean isGif(String address) {
        if (address == null || !address.startsWith("http")) return false;
        String lower = address.toLowerCase(Locale.ROOT);
        String path = pathOf(lower);
        return lower.contains("giphy.com") || (path != null && path.endsWith(".gif"));
    }

    // ── The file store ───────────────────────────────────────────────────────

    /** The favorites folder under a files directory. */
    public static File folder(File filesDir) {
        return new File(filesDir, DIRECTORY);
    }

    /** Whether {@code key} is a favorite. */
    public static boolean has(File folder, String key) {
        return validKey(key) && new File(folder, key + RECORD).isFile();
    }

    /** How many records are kept, readable or not. */
    public static int count(File folder) {
        int count = 0;
        String[] names = folder.list();
        if (names == null) return 0;
        for (String name : names) {
            if (name.endsWith(RECORD)) count++;
        }
        return count;
    }

    /** Every favorite that reads back, newest first. A record that does not read is left out. */
    public static List<Favorite> list(File folder) {
        List<Favorite> kept = new ArrayList<>();
        File[] files = folder.listFiles();
        if (files == null) return kept;
        for (File file : files) {
            String name = file.getName();
            if (!name.endsWith(RECORD) || !file.isFile()) continue;
            String key = name.substring(0, name.length() - RECORD.length());
            try {
                Favorite favorite = decode(key, new String(read(file), StandardCharsets.UTF_8));
                if (favorite != null) kept.add(favorite);
            } catch (IOException | RuntimeException unreadable) {
                // one bad record never hides the rest
            }
        }
        kept.sort(Comparator.naturalOrder());
        return kept;
    }

    /**
     * Keeps {@code favorite}. False when {@link #MOST} are kept already and this is a new one.
     * Throws when the folder or the record cannot be written.
     */
    public static boolean add(File folder, Favorite favorite) throws IOException {
        if (favorite == null || !validKey(favorite.key)) return false;
        if (!folder.mkdirs() && !folder.isDirectory()) {
            throw new IOException("no folder for favorite GIFs");
        }
        if (!has(folder, favorite.key) && count(folder) >= MOST) return false;
        write(folder, favorite.key + RECORD, encode(favorite).getBytes(StandardCharsets.UTF_8));
        return true;
    }

    /** Takes {@code key} out of the favorites. Answers whether it was one. */
    public static boolean remove(File folder, String key) {
        return validKey(key) && new File(folder, key + RECORD).delete();
    }

    private static boolean validKey(String key) {
        return key != null && key.matches("[0-9a-f]{64}");
    }

    private static void write(File folder, String name, byte[] bytes) throws IOException {
        File work = new File(folder, name + ".tmp");
        try (FileOutputStream out = new FileOutputStream(work)) {
            out.write(bytes);
            out.getFD().sync();
        }
        File kept = new File(folder, name);
        if (!work.renameTo(kept)) {
            work.delete();
            throw new IOException("a favorite GIF's record was not kept");
        }
    }

    private static byte[] read(File file) throws IOException {
        long length = file.length();
        if (length <= 0 || length > LARGEST) throw new IOException("a favorite GIF's record is not readable");
        byte[] bytes = new byte[(int) length];
        try (InputStream in = new FileInputStream(file)) {
            int at = 0;
            while (at < bytes.length) {
                int read = in.read(bytes, at, bytes.length - at);
                if (read < 0) throw new IOException("a favorite GIF's record ended early");
                at += read;
            }
        }
        return bytes;
    }

    // ── The record format (plain text: no Android JSON in a JVM-tested class) ──

    static String encode(Favorite favorite) {
        StringBuilder text = new StringBuilder(HEADER).append('\n');
        text.append("name=").append(escape(favorite.name)).append('\n');
        text.append("added=").append(favorite.added).append('\n');
        for (String address : favorite.addresses) {
            text.append("address=").append(escape(address)).append('\n');
        }
        return text.toString();
    }

    /** The favorite {@code text} holds under {@code key}, or null when it does not read. */
    static Favorite decode(String key, String text) {
        if (text == null) return null;
        String[] lines = text.split("\\r?\\n", -1);
        if (lines.length == 0 || !HEADER.equals(lines[0].trim())) return null;
        String name = null;
        long added = 0;
        List<String> addresses = new ArrayList<>();
        for (int i = 1; i < lines.length; i++) {
            String line = lines[i];
            int eq = line.indexOf('=');
            if (eq < 0) continue;
            String field = line.substring(0, eq);
            String value = unescape(line.substring(eq + 1));
            switch (field) {
                case "name":
                    name = value.isEmpty() ? null : value;
                    break;
                case "added":
                    try {
                        added = Long.parseLong(value);
                    } catch (NumberFormatException ignored) {
                        added = 0;
                    }
                    break;
                case "address":
                    if (!value.isEmpty()) addresses.add(value);
                    break;
                default:
                    break;
            }
        }
        return addresses.isEmpty() ? null : new Favorite(key, name, addresses, added);
    }

    private static String escape(String text) {
        if (text == null) return "";
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '\\': out.append("\\\\"); break;
                case '\n': out.append("\\n"); break;
                case '\r': out.append("\\r"); break;
                default: out.append(c);
            }
        }
        return out.toString();
    }

    private static String unescape(String text) {
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != '\\' || i + 1 >= text.length()) {
                out.append(c);
                continue;
            }
            char next = text.charAt(++i);
            switch (next) {
                case 'n': out.append('\n'); break;
                case 'r': out.append('\r'); break;
                case '\\': out.append('\\'); break;
                default: out.append('\\').append(next);
            }
        }
        return out.toString();
    }

    // ── The menu's rows ─────────────────────────────────────────────────────

    /** What the comment menu should offer for a comment's media. */
    public static final class MenuPlan {
        /** The GIF's key when a favorite row belongs in the menu, else null. */
        public final String candidateKey;
        /** Whether that GIF is already a favorite (the row then removes it). */
        public final boolean favorite;
        /** How many favorites are kept, for the list row (0 = no list row). */
        public final int kept;

        MenuPlan(String candidateKey, boolean favorite, int kept) {
            this.candidateKey = candidateKey;
            this.favorite = favorite;
            this.kept = kept;
        }
    }

    /** The rows a comment with {@code media} gets: a GIF is favoritable, kept ones are listable. */
    public static MenuPlan plan(File folder, List<String> media) {
        boolean gif = false;
        if (media != null) {
            for (String address : media) {
                if (isGif(address)) {
                    gif = true;
                    break;
                }
            }
        }
        Favorite candidate = gif ? candidate(null, media, 0) : null;
        int kept = count(folder);
        return new MenuPlan(candidate == null ? null : candidate.key,
                candidate != null && has(folder, candidate.key), kept);
    }

    /** A favorite's label in a list: its name, else the GIF file's name, else "GIF". */
    public static String displayName(Favorite favorite) {
        if (favorite == null) return "GIF";
        if (favorite.name != null && !favorite.name.isEmpty()) return favorite.name;
        for (String address : favorite.addresses) {
            String path = pathOf(address);
            if (path == null || path.isEmpty()) continue;
            int slash = path.lastIndexOf('/');
            String last = slash >= 0 ? path.substring(slash + 1) : path;
            if (!last.isEmpty()) return last;
        }
        return "GIF";
    }

    /** {@code addresses} without blanks or repeats, http(s) ones only, in their order. */
    private static List<String> clean(List<String> addresses) {
        List<String> out = new ArrayList<>();
        if (addresses == null) return out;
        Set<String> seen = new LinkedHashSet<>();
        for (String address : addresses) {
            if (address == null) continue;
            String trimmed = address.trim();
            if (!trimmed.startsWith("http") || !seen.add(trimmed)) continue;
            out.add(trimmed);
        }
        return out;
    }
}
