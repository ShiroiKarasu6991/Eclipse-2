package io.github.somilkhan.instaeclipse2.mods.media;
import io.github.somilkhan.instaeclipse2.utils.core.DexKitQueryCache;

import io.github.somilkhan.instaeclipse2.utils.core.IgModels;

import org.luckypray.dexkit.DexKitBridge;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import org.luckypray.dexkit.result.MethodData;

import io.github.somilkhan.instaeclipse2.compat.XC_MethodHook;
import io.github.somilkhan.instaeclipse2.compat.XposedBridge;
import io.github.somilkhan.instaeclipse2.utils.core.JitGuard;

import android.content.Context;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

import io.github.somilkhan.instaeclipse2.utils.log.ModuleLog;

/**
 * Media attached to a comment (#242): photo comments carry a com.instagram.feed.media.Media
 * (media_info / media_comment_info), GIF comments a Giphy schema object whose images expose a
 * real-named getUrl(). Pando-backed schemas keep their data behind getters, so besides fields we
 * also call no-arg getters whose return type is Media or a Comment/Giphy/MediaInfo schema type.
 */
public final class CommentMedia {

    private static final String MEDIA = "com.instagram.feed.media.Media";
    private static final String SESSION = "com.instagram.common.session.UserSession";

    private CommentMedia() {}

    /** Downloadable URLs for the comment's attached media; empty when it has none. */
    public static List<String> urls(Context ctx, Object comment) {
        List<String> out = new ArrayList<>();
        if (comment == null) return out;
        try {
            List<String> gif = gifUrls(comment);
            if (!gif.isEmpty()) return gif;
            Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
            ArrayDeque<Object[]> queue = new ArrayDeque<>();
            queue.add(new Object[]{comment, 0});
            while (!queue.isEmpty() && seen.size() < 400) {
                Object[] e = queue.poll();
                Object o = e[0];
                int depth = (int) e[1];
                if (o == null || !seen.add(o)) continue;
                Class<?> c = o.getClass();
                if (c.getName().equals(MEDIA)) {
                    List<String> u = FeedVideoDownloadHook.extractAllUrlsFromMedia(ctx, o);
                    if (u != null && !u.isEmpty()) return u;
                    continue;
                }
                if (c.getName().toLowerCase(java.util.Locale.ROOT).contains("giphy")) {
                    String g = giphyUrl(o);
                    if (g != null) { out.add(g); return out; }
                }
                if (depth >= 5) continue;
                String n = c.getName();
                if (!n.startsWith("X.") && !n.startsWith("com.instagram.")) continue;
                for (Class<?> k = c; k != null && k != Object.class; k = k.getSuperclass()) {
                    for (Field f : k.getDeclaredFields()) {
                        if (Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive() || f.getType() == String.class) continue;
                        try { f.setAccessible(true); queue.add(new Object[]{f.get(o), depth + 1}); } catch (Throwable ignored) {}
                    }
                }
                for (Method m : c.getMethods()) {
                    if (m.getParameterCount() != 0 || Modifier.isStatic(m.getModifiers())) continue;
                    if (m.getReturnType() == String.class) {
                        try {
                            Object r = m.invoke(o);
                            // Only clearly-GIF values here: a generic CDN URL on the comment
                            // subtree is usually the author's profile picture, and offering
                            // that as "comment media" would download the wrong file.
                            if (r instanceof String s && isGifUrl(s) && !out.contains(s)) out.add(s);
                        } catch (Throwable ignored) {}
                        continue;
                    }
                    String rt = m.getReturnType().getName();
                    if (rt.equals(MEDIA) || (rt.startsWith("com.instagram.api.schemas.")
                            && (rt.contains("Comment") || rt.contains("Giphy") || rt.contains("MediaInfo")))) {
                        try { queue.add(new Object[]{m.invoke(o), depth + 1}); } catch (Throwable ignored) {}
                    }
                }
            }
        } catch (Throwable t) {
            ModuleLog.line("(Eclipse2|CommentMedia) ⚠️ " + t);
        }
        return out;
    }

    // ── GIF info by shape, no class name ─────────────────────────────────────
    //
    // HushGram (github.com/SysAdminDoc/HushGram, CommentPhoto.java) reads a GIF comment as: the
    // selected comment's raw comment (a field on it), then the raw comment interface's own no-arg
    // getter returning CommentGiphyMediaInfoIntf, then that model's two image sets, each set's
    // fixed_height rendition, and the rendition's url / webp / mp4 strings. Instagram renames all
    // of those classes and methods on every build, so the chain is found here by shape instead:
    // info = two getters returning an images interface, images = a getter returning a rendition
    // interface, rendition = three String getters (url, webp, mp4) and Integer width/height.

    private static final int GIF_DEPTH = 4;
    private static final int GIF_OBJECTS = 300;

    /** The GIF a comment carries, its GIF URL first; empty when no GIF model is reachable. */
    public static List<String> gifUrls(Object root) {
        Object info = gifInfo(root);
        return info == null ? Collections.emptyList() : gifInfoUrls(info);
    }

    /**
     * The Giphy info model reachable from [root]: [root] itself, a field of it (the raw comment on
     * a selected comment), a no-arg interface getter's answer, or an item of a list. Null if none.
     */
    static Object gifInfo(Object root) {
        if (root == null) return null;
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        ArrayDeque<Object[]> queue = new ArrayDeque<>();
        queue.add(new Object[]{root, 0});
        while (!queue.isEmpty() && seen.size() < GIF_OBJECTS) {
            Object[] entry = queue.poll();
            Object o = entry[0];
            int depth = (int) entry[1];
            if (o == null || !seen.add(o)) continue;
            if (isGifInfoModel(o.getClass())) return o;
            Object read = readGifInfo(o);
            if (read != null) return read;
            if (depth >= GIF_DEPTH) continue;
            if (o instanceof Iterable<?> items) {
                for (Object item : items) queue.add(new Object[]{item, depth + 1});
                continue;
            }
            if (o.getClass().isArray()) {
                for (int i = 0, n = java.lang.reflect.Array.getLength(o); i < n; i++) {
                    queue.add(new Object[]{java.lang.reflect.Array.get(o, i), depth + 1});
                }
                continue;
            }
            Class<?> c = o.getClass();
            String n = c.getName();
            if (n.startsWith("android.") || n.startsWith("androidx.") || n.startsWith("java.")
                    || n.startsWith("kotlin.") || n.startsWith("kotlinx.")) continue;
            for (Class<?> k = c; k != null && k != Object.class; k = k.getSuperclass()) {
                for (Field f : k.getDeclaredFields()) {
                    if (!wrappable(f.getType())) continue;
                    try { f.setAccessible(true); queue.add(new Object[]{f.get(o), depth + 1}); } catch (Throwable ignored) {}
                }
            }
            for (Method m : interfaceMethods(c)) {
                if (m.getParameterCount() != 0 || Modifier.isStatic(m.getModifiers()) || !wrappable(m.getReturnType())) continue;
                try { queue.add(new Object[]{m.invoke(o), depth + 1}); } catch (Throwable ignored) {}
            }
        }
        return null;
    }

    /** [o]'s interface getter that returns a Giphy info model, called, or null. */
    private static Object readGifInfo(Object o) {
        for (Method m : interfaceMethods(o.getClass())) {
            if (m.getParameterCount() != 0 || Modifier.isStatic(m.getModifiers()) || !isGifInfoModel(m.getReturnType())) continue;
            try {
                Object info = m.invoke(o);
                if (info != null) return info;
            } catch (Throwable ignored) {}
        }
        return null;
    }

    /** An object a walk may follow: an app model, never a Context, a View or a platform object. */
    private static boolean wrappable(Class<?> type) {
        if (type.isPrimitive() || type == String.class || type == Object.class) return false;
        if (Context.class.isAssignableFrom(type) || android.view.View.class.isAssignableFrom(type)) return false;
        String n = type.getName();
        return !n.startsWith("android.") && !n.startsWith("androidx.") && !n.startsWith("java.")
                && !n.startsWith("kotlin.") && !n.startsWith("kotlinx.");
    }

    /** Every interface of [type], its superclasses' included, once each. */
    static List<Class<?>> interfacesOf(Class<?> type) {
        List<Class<?>> out = new ArrayList<>();
        for (Class<?> k = type; k != null && k != Object.class; k = k.getSuperclass()) {
            for (Class<?> i : k.getInterfaces()) addInterface(i, out);
        }
        return out;
    }

    private static void addInterface(Class<?> i, List<Class<?>> out) {
        if (i == null || out.contains(i)) return;
        out.add(i);
        for (Class<?> parent : i.getInterfaces()) addInterface(parent, out);
    }

    /** No-arg methods declared on [type]'s interfaces, one per name and return type. */
    static List<Method> interfaceMethods(Class<?> type) {
        List<Method> out = new ArrayList<>();
        Set<String> seen = new java.util.HashSet<>();
        for (Class<?> i : interfacesOf(type)) {
            for (Method m : i.getDeclaredMethods()) {
                if (!seen.add(m.getName() + m.getReturnType().getName())) continue;
                out.add(m);
            }
        }
        return out;
    }

    /** Whether [type] is (or implements) the Giphy info model, by shape. */
    static boolean isGifInfoModel(Class<?> type) {
        if (type.isInterface() && gifInfoShape(type)) return true;
        for (Class<?> i : interfacesOf(type)) if (gifInfoShape(i)) return true;
        return false;
    }

    private static boolean gifInfoShape(Class<?> type) {
        if (!type.isInterface()) return false;
        int imageSets = 0;
        boolean title = false;
        for (Method m : type.getDeclaredMethods()) {
            if (m.getParameterCount() != 0 || Modifier.isStatic(m.getModifiers())) continue;
            Class<?> rt = m.getReturnType();
            if (rt == String.class) title = true;
            else if (imagesShape(rt)) imageSets++;
        }
        return imageSets >= 2 && title;
    }

    private static boolean imagesShape(Class<?> type) {
        if (!type.isInterface()) return false;
        for (Method m : type.getDeclaredMethods()) {
            if (m.getParameterCount() != 0 || Modifier.isStatic(m.getModifiers())) continue;
            if (renditionShape(m.getReturnType())) return true;
        }
        return false;
    }

    private static boolean renditionShape(Class<?> type) {
        if (!type.isInterface()) return false;
        int strings = 0, numbers = 0;
        for (Method m : type.getDeclaredMethods()) {
            if (m.getParameterCount() != 0 || Modifier.isStatic(m.getModifiers())) continue;
            Class<?> rt = m.getReturnType();
            if (rt == String.class) strings++;
            else if (rt == Integer.class || rt == int.class) numbers++;
        }
        return strings >= 3 && numbers >= 1;
    }

    // --- GIF accessor capture ------------------------------------------------
    // IG itself asks the comment schema for its Giphy info while it renders a GIF
    // comment row. Hooking every no-arg accessor that returns the info interface gives
    // us the object the comment model keeps, without knowing any obfuscated name.

    private static final int RECENT_GIF_MAX = 8;
    private static final long RECENT_GIF_TTL_MS = 5L * 60 * 1000;
    private static final java.util.ArrayDeque<Object[]> RECENT_GIF = new java.util.ArrayDeque<>();

    private static void rememberGifInfo(Object info) {
        if (info == null) return;
        synchronized (RECENT_GIF) {
            RECENT_GIF.addFirst(new Object[]{info, System.currentTimeMillis()});
            while (RECENT_GIF.size() > RECENT_GIF_MAX) RECENT_GIF.removeLast();
        }
    }

    /** GIF URLs of the most recently bound comment GIF; the menu opens right after the row renders. */
    public static List<String> recentGifUrls() {
        Object info = null;
        long now = System.currentTimeMillis();
        synchronized (RECENT_GIF) {
            for (Object[] e : RECENT_GIF) {
                if (now - (long) e[1] <= RECENT_GIF_TTL_MS) { info = e[0]; break; }
            }
        }
        return gifInfoUrls(info);
    }

    /**
     * Hooks every no-arg accessor returning {@code CommentGiphyMediaInfoIntf} so a GIF that
     * Instagram resolved for rendering can be downloaded from the comment menu.
     */
    public static void trackGiphyAccessors(DexKitBridge bridge, ClassLoader classLoader) {
        try {
            List<MethodData> accessors = DexKitQueryCache.findMethod(bridge, FindMethod.create()
                    .matcher(MethodMatcher.create()
                            .returnType("com.instagram.api.schemas.CommentGiphyMediaInfoIntf")
                            .paramCount(0)));
            int hooked = 0;
            for (MethodData md : accessors) {
                try {
                    Method m = md.getMethodInstance(classLoader);
                    XposedBridge.hookMethod(m, new XC_MethodHook() {
                        @Override protected void afterHookedMethod(MethodHookParam p) {
                            JitGuard.tick(p.method);
                            rememberGifInfo(p.getResult());
                        }
                    });
                    hooked++;
                } catch (Throwable ignored) {
                }
            }
            ModuleLog.line("(Eclipse2|CommentMedia) GIF accessors: " + accessors.size()
                    + " found, " + hooked + " hooked");
        } catch (Throwable t) {
            ModuleLog.line("(Eclipse2|CommentMedia) GIF accessor discovery: " + t);
        }
    }

    /**
     * The GIF's URLs as [info] lists them: each image set's renditions, Instagram's own copy or
     * Giphy's, the getUrl() answer (the GIF) before the webp and mp4, duplicates dropped.
     */
    static List<String> gifInfoUrls(Object info) {
        List<String> out = new ArrayList<>();
        if (info == null) return out;
        for (Object images : returned(info, CommentMedia::imagesShape)) {
            for (Object rendition : returned(images, CommentMedia::renditionShape)) {
                List<String> named = new ArrayList<>();
                List<String> urls = new ArrayList<>();
                for (Method m : interfaceMethods(rendition.getClass())) {
                    if (m.getParameterCount() != 0 || Modifier.isStatic(m.getModifiers()) || m.getReturnType() != String.class) continue;
                    try {
                        Object value = m.invoke(rendition);
                        if (!(value instanceof String s) || !s.startsWith("http") || urls.contains(s) || named.contains(s)) continue;
                        if (m.getName().equals("getUrl")) named.add(s); else urls.add(s);
                    } catch (Throwable ignored) {}
                }
                urls.sort((a, b) -> Boolean.compare(isGifUrl(b), isGifUrl(a)));
                for (String url : named) if (!out.contains(url)) out.add(url);
                for (String url : urls) if (!out.contains(url)) out.add(url);
            }
        }
        return out;
    }

    /** The answers of [o]'s no-arg interface getters whose return type has [shape]. */
    private static List<Object> returned(Object o, java.util.function.Predicate<Class<?>> shape) {
        List<Object> out = new ArrayList<>();
        if (o == null) return out;
        for (Method m : interfaceMethods(o.getClass())) {
            if (m.getParameterCount() != 0 || Modifier.isStatic(m.getModifiers()) || !shape.test(m.getReturnType())) continue;
            try {
                Object value = m.invoke(o);
                if (value != null && !out.contains(value)) out.add(value);
            } catch (Throwable ignored) {}
        }
        return out;
    }

    /** An http URL that looks like comment media: a Giphy GIF or an Instagram/Facebook CDN file. */
    private static boolean looksLikeMediaUrl(String url) {
        if (url == null || !url.startsWith("http")) return false;
        String u = url.toLowerCase(java.util.Locale.ROOT);
        return isGifUrl(url) || u.contains("cdninstagram.com") || u.contains("fbcdn.net");
    }

    /** A URL that is clearly an (animated) GIF: a Giphy rendition or a .gif path. */
    static boolean isGifUrl(String url) {
        if (url == null || !url.startsWith("http")) return false;
        String u = url.toLowerCase(java.util.Locale.ROOT);
        int q = u.indexOf('?');
        String path = q >= 0 ? u.substring(0, q) : u;
        return u.contains("giphy.com") || path.endsWith(".gif");
    }

    /** First http URL reachable through getUrl()-style getters of a Giphy schema object. */
    private static String giphyUrl(Object o) {
        try {
            for (Method m : o.getClass().getMethods()) {
                if (m.getParameterCount() != 0 || Modifier.isStatic(m.getModifiers())) continue;
                if (m.getReturnType() == String.class && m.getName().equals("getUrl")) {
                    Object r = m.invoke(o);
                    if (r instanceof String s && s.startsWith("http")) return s;
                }
            }
            for (Method m : o.getClass().getMethods()) {
                if (m.getParameterCount() != 0 || Modifier.isStatic(m.getModifiers())) continue;
                if (m.getReturnType().getName().startsWith("com.instagram.api.schemas.")) {
                    Object r = m.invoke(o);
                    if (r != null && r != o) {
                        for (Method g : r.getClass().getMethods()) {
                            if (g.getParameterCount() == 0 && g.getReturnType() == String.class && g.getName().equals("getUrl")) {
                                Object u = g.invoke(r);
                                if (u instanceof String s && s.startsWith("http")) return s;
                            }
                        }
                    }
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    /** Post of the comments sheet opened last (the sheet fragment holds its Media). */
    private static volatile java.lang.ref.WeakReference<Object> sheetMedia = new java.lang.ref.WeakReference<>(null);

    private static volatile String sheetMediaId;

    /** The post id among the fragment's arguments: a "media_id"-like key, else a "<pk>_<ownerId>" value. */
    private static String mediaIdFromArgs(Object fragment) {
        try {
            Field f = null;
            for (Class<?> k = fragment.getClass(); k != null && f == null; k = k.getSuperclass())
                try { f = k.getDeclaredField("mArguments"); } catch (NoSuchFieldException ignored) {}
            if (f == null) return null;
            f.setAccessible(true);
            android.os.Bundle b = (android.os.Bundle) f.get(fragment);
            if (b == null) return null;
            String byValue = null;
            for (String key : b.keySet()) {
                Object v = b.get(key);
                if (!(v instanceof String s)) continue;
                if (key.toLowerCase(java.util.Locale.ROOT).contains("media_id") && s.matches("[0-9]+(_[0-9]+)?")) return s;
                if (byValue == null && s.matches("[0-9]{6,}_[0-9]+")) byValue = s;
            }
            return byValue;
        } catch (Throwable t) {
            return null;
        }
    }

    /** Comments sheet = fragment whose method uses "Failed to ingest comments close signal" (X.0Ivg on
     *  452); after onViewCreated its Media is remembered so comment downloads know the post's author. */
    public static void trackCommentSheet(org.luckypray.dexkit.DexKitBridge bridge, ClassLoader cl) {
        try {
            for (org.luckypray.dexkit.result.MethodData md : DexKitQueryCache.findMethod(bridge, org.luckypray.dexkit.query.FindMethod.create()
                    .matcher(org.luckypray.dexkit.query.matchers.MethodMatcher.create().usingStrings("Failed to ingest comments close signal")))) {
                Class<?> frag = cl.loadClass(md.getClassName());
                Method ovc = frag.getDeclaredMethod("onViewCreated", android.view.View.class, android.os.Bundle.class);
                io.github.somilkhan.instaeclipse2.compat.XposedBridge.hookMethod(ovc, new io.github.somilkhan.instaeclipse2.compat.XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam p) { io.github.somilkhan.instaeclipse2.utils.core.JitGuard.tick(p.method);
                        Object m = firstOfType(p.thisObject, MEDIA, 3, null);
                        sheetMedia = new java.lang.ref.WeakReference<>(m);
                        sheetMediaId = mediaIdFromArgs(p.thisObject);
                        ModuleLog.line("(Eclipse2|CommentMedia) sheet media=" + (m != null) + " id=" + sheetMediaId);
                    }
                });
                return;
            }
        } catch (Throwable t) {
            ModuleLog.line("(Eclipse2|CommentMedia) sheet hook: " + t);
        }
    }

    /** {commenter, post author} usernames: the comment's own User, and the owner of the post's Media
     *  (found by media id among the comment sheet's objects). Either may be null. */
    public static String[] names(Object comment, String mediaId, Object... roots) {
        String commenter = null, author = null;
        if (mediaId == null) mediaId = sheetMediaId; // the menu callback doesn't always pass the post id
        try {
            Object u = firstOfType(comment, IgModels.userClassName(), 2, null);
            if (u != null) commenter = io.github.somilkhan.instaeclipse2.utils.users.UserUtils.callUsernameGetter(u);
            String pk = mediaId != null ? mediaId.split("_")[0] : null;
            // IG's session media cache (com.instagram.feed.media.MediaCache keeps its real names)
            Object session = null;
            for (Object r : roots) if (session == null && r != null) session = firstOfType(r, SESSION, 3, null);
            if (session != null && mediaId != null) {
                try {
                    Class<?> cache = session.getClass().getClassLoader().loadClass("com.instagram.feed.media.MediaCache");
                    // getInstance takes a session supertype (UserSession/Session), not the concrete
                    // class firstOfType returned, so an exact getMethod(...) match misses it.
                    Method getInstance = compatibleSingleArgMethod(cache, "getInstance", session.getClass());
                    Object mc = getInstance != null ? getInstance.invoke(null, session) : null;
                    if (mc != null) {
                        Method get = cache.getMethod("get", String.class);
                        Object m = get.invoke(mc, mediaId);
                        if (m == null && !mediaId.equals(pk)) m = get.invoke(mc, pk);
                        if (m != null) author = FeedVideoDownloadHook.extractUsernameFromMediaObject(m);
                    }
                } catch (Throwable t) {
                    // the author-search fallback below still runs
                    ModuleLog.line("(Eclipse2|CommentMedia) media cache: " + t);
                }
            }
            for (Object r : roots) { // fallback: the post's Media among the sheet's objects
                if (author != null || r == null || pk == null) break;
                Object m = firstOfType(r, MEDIA, 4, pk);
                if (m != null) author = FeedVideoDownloadHook.extractUsernameFromMediaObject(m);
            }
            if (author == null && sheetMedia.get() != null) author = FeedVideoDownloadHook.extractUsernameFromMediaObject(sheetMedia.get());
            if (author == null) ModuleLog.line("(Eclipse2|CommentMedia) post author not found for " + mediaId + " session=" + (session != null));
        } catch (Throwable t) {
            ModuleLog.line("(Eclipse2|CommentMedia) names: " + t);
        }
        return new String[]{commenter, author};
    }

    /** Static single-argument method named {@code name} whose parameter accepts {@code argType}
     *  (the most specific one when several do), or null. Declared methods are scanned up the
     *  superclass chain because the session class is an implementation of the declared type. */
    static Method compatibleSingleArgMethod(Class<?> owner, String name, Class<?> argType) {
        Method best = null;
        for (Class<?> k = owner; k != null && k != Object.class; k = k.getSuperclass()) {
            for (Method m : k.getDeclaredMethods()) {
                if (!Modifier.isStatic(m.getModifiers()) || m.getParameterCount() != 1
                        || !m.getName().equals(name) || !m.getParameterTypes()[0].isAssignableFrom(argType)) continue;
                if (best == null || best.getParameterTypes()[0].isAssignableFrom(m.getParameterTypes()[0])) best = m;
            }
        }
        if (best != null) best.setAccessible(true);
        return best;
    }

    /** First object of class {@code type} reachable from root (if idPrefix != null: one holding a String
     *  field starting with it). */
    private static Object firstOfType(Object root, String type, int maxDepth, String idPrefix) {
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        ArrayDeque<Object[]> q = new ArrayDeque<>();
        q.add(new Object[]{root, 0});
        while (!q.isEmpty() && seen.size() < 3000) {
            Object[] e = q.poll();
            Object o = e[0];
            int d = (int) e[1];
            if (o == null || !seen.add(o)) continue;
            if (o.getClass().getName().equals(type)) {
                if (idPrefix == null || hasStringPrefix(o, idPrefix)) return o;
                continue;
            }
            if (o instanceof List<?> l) { if (d < maxDepth) for (Object it : l) q.add(new Object[]{it, d + 1}); continue; }
            if (d >= maxDepth) continue;
            String n = o.getClass().getName();
            if (!n.startsWith("X.") && !n.startsWith("com.instagram.")) continue;
            for (Class<?> k = o.getClass(); k != null && k != Object.class; k = k.getSuperclass())
                for (Field f : k.getDeclaredFields()) {
                    if (Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive() || f.getType() == String.class
                            || Context.class.isAssignableFrom(f.getType()) || android.view.View.class.isAssignableFrom(f.getType())) continue;
                    try { f.setAccessible(true); q.add(new Object[]{f.get(o), d + 1}); } catch (Throwable ignored) {}
                }
        }
        return null;
    }

    private static boolean hasStringPrefix(Object o, String prefix) {
        for (Class<?> k = o.getClass(); k != null && k != Object.class; k = k.getSuperclass())
            for (Field f : k.getDeclaredFields()) {
                if (f.getType() != String.class || Modifier.isStatic(f.getModifiers())) continue;
                try { f.setAccessible(true); if (f.get(o) instanceof String s && s.startsWith(prefix)) return true; } catch (Throwable ignored) {}
            }
        return false;
    }

    /** Single-file comment media (GIF or photo) is saved directly as
     *  {commenter}_comment_{gif|photo}_{postAuthor}_{commentId}_{date}.{gif|jpg}; several files open the
     *  regular download chooser. */
    public static void download(Context ctx, List<String> urls, String commentId, String commenter, String postAuthor) {
        String id = commentId != null ? commentId : "0";
        if (urls.size() == 1) {
            String url = urls.get(0);
            boolean gif = isGif(url);
            String fn = (commenter != null ? commenter : "unknown") + "_comment_" + (gif ? "gif" : "photo") + "_"
                    + (postAuthor != null ? postAuthor : "unknown") + "_" + id + "_"
                    + new java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(new java.util.Date())
                    + (gif ? ".gif" : ".jpg"); // the saver corrects the extension from the real file type
            io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(ctx, io.github.somilkhan.instaeclipse2.utils.i18n.I18n.t(ctx, io.github.somilkhan.instaeclipse2.R.string.ig_comment_gif_downloading),
                    android.widget.Toast.LENGTH_SHORT).show();
            new Thread(() -> {
                try { FeedVideoDownloadHook.downloadAndSave(ctx, url, fn, false, "comment"); }
                catch (Throwable t) { ModuleLog.line("(Eclipse2|CommentMedia) download: " + t); }
            }).start();
            return;
        }
        FeedVideoDownloadHook.showPostDownloadDialog(ctx, urls, "comment", id, 0);
    }

    private static boolean isGif(String url) {
        String u = url.toLowerCase(java.util.Locale.ROOT);
        int q = u.indexOf('?');
        String path = q >= 0 ? u.substring(0, q) : u;
        return u.contains("giphy.com") || path.endsWith(".gif");
    }
}
