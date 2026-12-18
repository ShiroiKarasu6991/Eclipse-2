package io.github.somilkhan.instaeclipse2.mods.network;

import java.util.HashMap;
import java.util.Map;

import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Pure-logic tests for {@link AppProxyHook}: server parsing and the property routing. */
public class AppProxyHookTest {

    @After
    public void clearServer() {
        AppProxyHook.clearProxyServer();
    }

    @Test
    public void normalizeAcceptsHostsAndIpv4WithPort() {
        assertEquals("proxy.example.com:3128", AppProxyHook.normalize(" Proxy.Example.COM:3128 "));
        assertEquals("proxy.example.com:3128", AppProxyHook.normalize("http://proxy.example.com:3128/"));
        assertEquals("10.0.0.2:8888", AppProxyHook.normalize("10.0.0.2:8888"));
        assertEquals("127.0.0.1:8080", AppProxyHook.normalize("127.0.0.1:8080"));
        assertEquals("a-b.c:1", AppProxyHook.normalize("a-b.c:1"));
        assertEquals("host.example:65535", AppProxyHook.normalize("host.example:65535"));
        assertEquals("", AppProxyHook.normalize("   "));
        assertNull(AppProxyHook.normalize(null));
    }

    @Test
    public void normalizeRejectsWhatInstagramCannotUse() {
        assertNull(AppProxyHook.normalize("proxy.example.com"));
        assertNull(AppProxyHook.normalize("socks5://proxy.example.com:1080"));
        assertNull(AppProxyHook.normalize("https://proxy.example.com:443"));
        assertNull(AppProxyHook.normalize("user:pass@proxy.example.com:8080"));
        assertNull(AppProxyHook.normalize("proxy.example.com:0"));
        assertNull(AppProxyHook.normalize("proxy.example.com:65536"));
        assertNull(AppProxyHook.normalize("proxy.example.com:80:90"));
        assertNull(AppProxyHook.normalize("proxy_example.com:8080"));
        assertNull(AppProxyHook.normalize("-proxy.example.com:8080"));
        assertNull(AppProxyHook.normalize("999.1.1.1:8080"));
        assertNull(AppProxyHook.normalize("1.2.3:8080"));
        assertNull(AppProxyHook.normalize("proxy.example.com:abc"));
    }

    @Test
    public void routeWritesBothSchemesOnlyWhenEnabledAndValid() {
        Map<String, String> properties = new HashMap<>();
        assertTrue(AppProxyHook.route(true, "proxy.example.com", 3128, properties::put));
        assertEquals("proxy.example.com", properties.get("https.proxyHost"));
        assertEquals("proxy.example.com", properties.get("http.proxyHost"));
        assertEquals("3128", properties.get("https.proxyPort"));
        assertEquals("3128", properties.get("http.proxyPort"));

        Map<String, String> disabled = new HashMap<>();
        assertFalse(AppProxyHook.route(false, "proxy.example.com", 3128, disabled::put));
        assertTrue(disabled.isEmpty());

        Map<String, String> noHost = new HashMap<>();
        assertFalse(AppProxyHook.route(true, null, 3128, noHost::put));
        assertTrue(noHost.isEmpty());

        Map<String, String> badPort = new HashMap<>();
        assertFalse(AppProxyHook.route(true, "proxy.example.com", 0, badPort::put));
        assertFalse(AppProxyHook.route(true, "proxy.example.com", 65536, badPort::put));
        assertTrue(badPort.isEmpty());
    }

    @Test
    public void settersConfigureAndClearTheServer() {
        assertFalse(AppProxyHook.isConfigured());

        AppProxyHook.setProxyServer("http://10.0.0.2:8888/");
        assertTrue(AppProxyHook.isConfigured());
        Map<String, String> properties = new HashMap<>();
        assertFalse(AppProxyHook.route(false, properties::put));
        assertTrue(AppProxyHook.route(true, properties::put));
        assertEquals("10.0.0.2", properties.get("http.proxyHost"));
        assertEquals("8888", properties.get("http.proxyPort"));

        AppProxyHook.setProxyPort(0);
        assertFalse(AppProxyHook.isConfigured());

        AppProxyHook.setProxyHost("Proxy.Example.com");
        AppProxyHook.setProxyPort(8080);
        assertTrue(AppProxyHook.isConfigured());
        Map<String, String> hostProperties = new HashMap<>();
        assertTrue(AppProxyHook.route(true, hostProperties::put));
        assertEquals("proxy.example.com", hostProperties.get("https.proxyHost"));

        AppProxyHook.setProxyServer("not a server");
        assertFalse(AppProxyHook.isConfigured());

        AppProxyHook.setProxyServer("proxy.example.com:3128");
        AppProxyHook.clearProxyServer();
        assertFalse(AppProxyHook.isConfigured());
    }
}
