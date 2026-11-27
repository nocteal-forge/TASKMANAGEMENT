package com.example.taskmanagement.dev;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/** LocalAccessGuardFilter(門番)の単体テスト。DB・Spring は使わない。 */
class LocalAccessGuardFilterTest {

    private final LocalAccessGuardFilter filter = new LocalAccessGuardFilter(8080, "http://127.0.0.1:5173");

    private MockHttpServletRequest request(String remoteAddr, String host, String origin) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/tasks/1");
        request.setRemoteAddr(remoteAddr);
        if (host != null) {
            request.addHeader("Host", host);
        }
        if (origin != null) {
            request.addHeader("Origin", origin);
        }
        return request;
    }

    /** 依頼を門番に通し、通った(後ろの処理が呼ばれた)かを返す。断られたときは、403 と JSON を確認する。 */
    private boolean passes(MockHttpServletRequest request) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request, response, chain);
        boolean passed = chain.getRequest() != null;
        if (!passed) {
            assertEquals(403, response.getStatus());
            assertTrue(response.getContentAsString(StandardCharsets.UTF_8).contains("\"code\":\"FORBIDDEN\""));
        } else {
            assertEquals(200, response.getStatus());
        }
        return passed;
    }

    @Test
    @DisplayName("自分自身(IPv4・IPv6 のループバック)からで、Host が正しければ通る")
    void allowsLoopback() throws Exception {
        assertTrue(passes(request("127.0.0.1", "127.0.0.1:8080", null)));
        assertTrue(passes(request("127.0.0.1", "localhost:8080", null)));
        assertTrue(passes(request("127.0.0.1", "LOCALHOST:8080", null))); // 大文字小文字は区別しない
        assertTrue(passes(request("::1", "127.0.0.1:8080", null)));
        assertTrue(passes(request("0:0:0:0:0:0:0:1", "127.0.0.1:8080", null)));
        assertTrue(passes(request("::ffff:127.0.0.1", "127.0.0.1:8080", null)));
    }

    @Test
    @DisplayName("ループバック以外からの接続は、403(同じ LAN・外部の IP・名前)")
    void rejectsNonLoopback() throws Exception {
        for (String remote : new String[] {"192.168.1.10", "10.0.0.5", "172.16.0.1", "8.8.8.8", "fe80::1",
                "2001:db8::1", "localhost", "example.com", ""}) {
            assertEquals(false, passes(request(remote, "127.0.0.1:8080", null)), "断られるべき: [" + remote + "]");
        }
    }

    @Test
    @DisplayName("Host が許可されたもの以外(別のドメイン・ポート違い・ポートなし・なし)は、403(DNS リバインディング対策)")
    void rejectsUnexpectedHost() throws Exception {
        for (String host : new String[] {"evil.example:8080", "evil.example", "127.0.0.1:5173", "127.0.0.1",
                "localhost", "127.0.0.1:8080.evil.example", "0.0.0.0:8080"}) {
            assertEquals(false, passes(request("127.0.0.1", host, null)), "断られるべき: [" + host + "]");
        }
        assertEquals(false, passes(request("127.0.0.1", null, null)));
    }

    @Test
    @DisplayName("Origin: ない依頼と、許可した出所は通る。それ以外は 403")
    void checksOrigin() throws Exception {
        assertTrue(passes(request("127.0.0.1", "127.0.0.1:8080", null)));
        assertTrue(passes(request("127.0.0.1", "127.0.0.1:8080", "http://127.0.0.1:5173")));
        for (String origin : new String[] {"http://evil.example", "http://localhost:5173", "https://127.0.0.1:5173",
                "http://127.0.0.1:5174", "null", ""}) {
            assertEquals(false, passes(request("127.0.0.1", "127.0.0.1:8080", origin)), "断られるべき: [" + origin + "]");
        }
    }

    @Test
    @DisplayName("X-Forwarded-For は信用しない(偽の「自分自身」で、通れない。逆に、外部の値でも、拒否の理由にならない)")
    void ignoresForwardedHeader() throws Exception {
        MockHttpServletRequest spoofed = request("192.168.1.10", "127.0.0.1:8080", null);
        spoofed.addHeader("X-Forwarded-For", "127.0.0.1");
        assertEquals(false, passes(spoofed));

        MockHttpServletRequest local = request("127.0.0.1", "127.0.0.1:8080", null);
        local.addHeader("X-Forwarded-For", "8.8.8.8");
        assertTrue(passes(local));
    }

    @Test
    @DisplayName("断った依頼は、後ろの処理(Controller)に届かない")
    void rejectedRequestNeverReachesTheChain() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request("8.8.8.8", "127.0.0.1:8080", null), response, chain);
        assertNull(chain.getRequest());
        assertEquals(403, response.getStatus());
        assertNotNull(response.getContentType());
    }

    @Test
    @DisplayName("ポートの設定を変えると、許可する Host も変わる")
    void allowedHostFollowsPort() throws Exception {
        LocalAccessGuardFilter other = new LocalAccessGuardFilter(9090, "http://127.0.0.1:5173");
        MockFilterChain chain = new MockFilterChain();
        other.doFilter(request("127.0.0.1", "127.0.0.1:9090", null), new MockHttpServletResponse(), chain);
        assertNotNull(chain.getRequest());

        MockFilterChain chain2 = new MockFilterChain();
        other.doFilter(request("127.0.0.1", "127.0.0.1:8080", null), new MockHttpServletResponse(), chain2);
        assertNull(chain2.getRequest());
    }
}
