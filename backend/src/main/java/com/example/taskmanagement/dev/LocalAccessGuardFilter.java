package com.example.taskmanagement.dev;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.InetAddress;
import java.util.Locale;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 【暫定・開発環境のみ】「門番」。認証のない暫定の API に、自分の Mac の外や、外部のサイトから、
 * アクセスされないようにする。正式な認証の実装時に、削除する。
 *
 * <p>次のどれかに当てはまる依頼を、403 で断る(docs/tech-stack.md 10.5 章)。
 * <ol>
 *   <li>接続元が、自分自身(ループバック)でない。X-Forwarded-For は、信用しない</li>
 *   <li>Host ヘッダーが、127.0.0.1:ポート / localhost:ポート 以外(DNS リバインディング対策)</li>
 *   <li>Origin ヘッダーがあり、許可した画面の出所(既定 http://127.0.0.1:5173)以外</li>
 * </ol>
 * 加えて、application-dev.yml の server.address=127.0.0.1 で、そもそも自分の Mac からしか、つながらない。
 */
@Component
@Profile("dev")
public class LocalAccessGuardFilter extends OncePerRequestFilter {

    private final Set<String> allowedHosts;
    private final Set<String> allowedOrigins;

    public LocalAccessGuardFilter(
            @Value("${server.port:8080}") int port,
            @Value("${dev.allowed-origin:http://127.0.0.1:5173}") String allowedOrigin) {
        this.allowedHosts = Set.of("127.0.0.1:" + port, "localhost:" + port);
        this.allowedOrigins = Set.of(allowedOrigin);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!isAllowed(request)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write("{\"code\":\"FORBIDDEN\",\"message\":\"forbidden\",\"errors\":[]}");
            return;
        }
        chain.doFilter(request, response);
    }

    /** 依頼を通してよいか。 */
    boolean isAllowed(HttpServletRequest request) {
        return isLoopback(request.getRemoteAddr())
                && isAllowedHost(request.getHeader("Host"))
                && isAllowedOrigin(request.getHeader("Origin"));
    }

    private static boolean isLoopback(String remoteAddr) {
        if (remoteAddr == null) {
            return false;
        }
        try {
            // ofLiteral は、IP アドレスの文字列だけを受け付ける(名前の解決=DNS は行わない)
            return InetAddress.ofLiteral(remoteAddr).isLoopbackAddress();
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private boolean isAllowedHost(String host) {
        return host != null && allowedHosts.contains(host.toLowerCase(Locale.ROOT));
    }

    /** Origin がない依頼(curl や、同じ出所の GET)は通す。ある場合は、許可した出所だけ。 */
    private boolean isAllowedOrigin(String origin) {
        return origin == null || allowedOrigins.contains(origin);
    }
}
