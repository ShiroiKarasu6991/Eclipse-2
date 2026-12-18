package io.github.somilkhan.instaeclipse2.mods.network;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.regex.Pattern;

import io.github.somilkhan.instaeclipse2.compat.XC_MethodHook;
import io.github.somilkhan.instaeclipse2.compat.XposedBridge;
import io.github.somilkhan.instaeclipse2.utils.log.ModuleLog;

/**
 * App-only proxy: sends Instagram's own network traffic through a user-set HTTP proxy while the
 * rest of the phone keeps its normal connection.
 *
 * <p>Instagram's network stack asks {@code TigonServiceLayer.getProxyHostAndPort()} where to send
 * a request, and that reads the standard Java proxy properties (the same ones Android fills in
 * from a Wi-Fi network's proxy). The hook calls {@link #route()} first thing there, so while the
 * feature is on and a server is set those properties name that server. The properties live in
 * Instagram's process, so other apps and the phone's network settings never see them.
 *
 * <p>With the feature off, no server set or anything thrown, the properties stay as Android set
 * them.
 */
public final class AppProxyHook {

    /** The properties Instagram reads, the HTTPS pair first, as Android writes them. */
    private static final String[] HOST_PROPERTIES = {"https.proxyHost", "http.proxyHost"};
    private static final String[] PORT_PROPERTIES = {"https.proxyPort", "http.proxyPort"};

    /** One part of a host name: letters, digits and hyphens, not starting or ending with a hyphen. */
    private static final String LABEL = "[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?";
    private static final Pattern HOST = Pattern.compile(LABEL + "(?:\\." + LABEL + ")*");
    private static final Pattern NUMBERS = Pattern.compile("[0-9.]+");
    private static final Pattern PORT = Pattern.compile("[0-9]{1,5}");

    private static volatile String proxyHost;
    private static volatile int proxyPort;
    private static boolean installed;

    private AppProxyHook() {}

    /**
     * Whether the feature is on.
     */
    static boolean featureFlagValue() {
        return io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags.appProxy;
    }

    /** Sets the proxy host alone (the wiring task passes the saved setting). */
    public static void setProxyHost(String host) {
        proxyHost = normalizeHost(host);
    }

    /** Sets the proxy port alone; a port outside 1..65535 leaves the proxy unconfigured. */
    public static void setProxyPort(int port) {
        proxyPort = port;
    }

    /**
     * Sets host and port from a "host:port" server string (an optional {@code http://} in front
     * and a trailing {@code /} are accepted). A blank or invalid value clears the proxy.
     */
    public static void setProxyServer(String server) {
        String normalized = normalize(server);
        if (normalized == null || normalized.isEmpty()) {
            clearProxyServer();
            return;
        }
        int colon = normalized.lastIndexOf(':');
        proxyHost = normalized.substring(0, colon);
        proxyPort = Integer.parseInt(normalized.substring(colon + 1));
    }

    /** Forgets the server; Instagram goes back to Android's proxy settings. */
    public static void clearProxyServer() {
        proxyHost = null;
        proxyPort = 0;
    }

    /** Whether a usable server is set (the feature switch is checked separately). */
    static boolean isConfigured() {
        return proxyHost != null && proxyPort >= 1 && proxyPort <= 65535;
    }

    /** Called first thing where Instagram reads its proxy. */
    public static void route() {
        try {
            route(featureFlagValue(), proxyHost, proxyPort, System::setProperty);
        } catch (Throwable ignored) {
            // A property write must never break Instagram's network dispatch.
        }
    }

    /** Package-private overload for the configured server, used by the unit tests. */
    static boolean route(boolean enabled, BiConsumer<String, String> setter) {
        return route(enabled, proxyHost, proxyPort, setter);
    }

    /**
     * Points the four proxy properties at {@code host:port} when {@code enabled} and the server is
     * valid, and reports whether it did. Pure apart from the given setter, so it is unit tested.
     */
    static boolean route(boolean enabled, String host, int port, BiConsumer<String, String> setter) {
        if (!enabled || host == null || port < 1 || port > 65535) return false;
        String portText = Integer.toString(port);
        for (String property : HOST_PROPERTIES) setter.accept(property, host);
        for (String property : PORT_PROPERTIES) setter.accept(property, portText);
        return true;
    }

    /**
     * Hooks every {@code getProxyHostAndPort} method on Instagram's Tigon service layer. Safe to
     * call more than once: the hooks are installed only once.
     */
    public static synchronized void install(ClassLoader classLoader) {
        if (installed || classLoader == null) return;
        try {
            Class<?> tigon = Class.forName("com.instagram.api.tigon.TigonServiceLayer", false, classLoader);
            XC_MethodHook hook = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    route();
                }
            };
            Set<String> seen = new HashSet<>();
            int hooked = 0;
            for (Class<?> type = tigon; type != null && type != Object.class; type = type.getSuperclass()) {
                for (Method method : type.getDeclaredMethods()) {
                    if (!method.getName().equals("getProxyHostAndPort")) continue;
                    if (method.isSynthetic() || method.isBridge() || Modifier.isAbstract(method.getModifiers())) continue;
                    if (!seen.add(method.toString())) continue;
                    XposedBridge.hookMethod(method, hook);
                    hooked++;
                }
            }
            if (hooked > 0) {
                installed = true;
                io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker.setHooked("AppProxy");
                ModuleLog.line("(Eclipse 2 | AppProxy): hooked " + hooked + " getProxyHostAndPort method(s)");
            } else {
                ModuleLog.line("(Eclipse 2 | AppProxy): no getProxyHostAndPort method found");
            }
        } catch (Throwable t) {
            ModuleLog.line("(Eclipse 2 | AppProxy): ⚠️ " + t.getMessage());
        }
    }

    /**
     * The server in {@code text} as host:port, lower case, with an {@code http://} in front or a
     * {@code /} after taken off, "" when {@code text} is blank, or null when it isn't a server. The
     * host is a name or an IPv4 address and the port a number from 1 to 65535. A user name, a
     * password or another scheme (https, socks) isn't taken, since Instagram can't use them.
     */
    static String normalize(String text) {
        if (text == null) return null;
        String server = text.trim();
        if (server.isEmpty()) return "";
        if (server.regionMatches(true, 0, "http://", 0, 7)) server = server.substring(7);
        if (server.endsWith("/")) server = server.substring(0, server.length() - 1);
        int colon = server.indexOf(':');
        if (colon <= 0 || colon != server.lastIndexOf(':')) return null;
        String host = server.substring(0, colon).toLowerCase(Locale.ROOT);
        String port = server.substring(colon + 1);
        if (host.length() > 253 || !HOST.matcher(host).matches() || !PORT.matcher(port).matches()) return null;
        if (NUMBERS.matcher(host).matches() && !ipv4(host)) return null;
        int number = Integer.parseInt(port);
        if (number < 1 || number > 65535) return null;
        return host + ":" + number;
    }

    /** A single host name or IPv4 address in lower case, or null when {@code host} isn't one. */
    static String normalizeHost(String host) {
        if (host == null) return null;
        String value = host.trim().toLowerCase(Locale.ROOT);
        if (value.regionMatches(true, 0, "http://", 0, 7)) value = value.substring(7);
        if (value.endsWith("/")) value = value.substring(0, value.length() - 1);
        if (value.isEmpty() || value.length() > 253 || !HOST.matcher(value).matches()) return null;
        if (NUMBERS.matcher(value).matches() && !ipv4(value)) return null;
        return value;
    }

    /** Whether {@code host}, all digits and dots, is four numbers from 0 to 255. */
    private static boolean ipv4(String host) {
        String[] parts = host.split("\\.", -1);
        if (parts.length != 4) return false;
        for (String part : parts) {
            if (part.isEmpty() || part.length() > 3 || Integer.parseInt(part) > 255) return false;
        }
        return true;
    }
}
