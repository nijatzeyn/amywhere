package com.amywhere.common;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/** Limits the requests of one client, in windows that start with its first request. */
class RateLimitInterceptor implements HandlerInterceptor {

    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final WebProperties properties;
    private final Cache<String, AtomicInteger> requests =
            Caffeine.newBuilder().expireAfterWrite(WINDOW).maximumSize(100_000).build();

    RateLimitInterceptor(WebProperties properties) {
        this.properties = properties;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;   // preflight
        }
        String client = clientOf(request);
        if (client != null && requests.get(client, key -> new AtomicInteger()).incrementAndGet()
                > properties.requestsPerMinute()) {
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(WINDOW.toSeconds()));
            throw ApiException.tooManyRequests();
        }
        return true;
    }

    /** Null if our web server did not say for whom it asks. Then there is nobody to limit. */
    private String clientOf(HttpServletRequest request) {
        if (isOurWebServer(request)) {
            return request.getHeader("X-Client-IP");
        }
        // Only a header that the hosting proxy overwrites can be trusted, so it must be configured.
        String header = properties.clientIpHeader();
        String ip = header.isBlank() ? null : request.getHeader(header);
        return ip == null ? request.getRemoteAddr() : ip;
    }

    private boolean isOurWebServer(HttpServletRequest request) {
        String key = request.getHeader("X-Server-Key");
        return key != null && !properties.serverKey().isBlank() && MessageDigest.isEqual(
                key.getBytes(StandardCharsets.UTF_8), properties.serverKey().getBytes(StandardCharsets.UTF_8));
    }
}
