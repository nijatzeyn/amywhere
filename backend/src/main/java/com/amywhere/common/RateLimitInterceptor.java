package com.amywhere.common;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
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
        boolean isPreflight = HttpMethod.OPTIONS.matches(request.getMethod());
        if (!isPreflight && requests.get(clientOf(request), key -> new AtomicInteger()).incrementAndGet()
                > properties.requestsPerMinute()) {
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(WINDOW.toSeconds()));
            throw ApiException.tooManyRequests();
        }
        return true;
    }

    /** Only a header that our own proxy overwrites can be trusted, so it must be configured. */
    private String clientOf(HttpServletRequest request) {
        String header = properties.clientIpHeader();
        String ip = header.isBlank() ? null : request.getHeader(header);
        return ip == null ? request.getRemoteAddr() : ip;
    }
}
