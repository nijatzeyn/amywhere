package com.amywhere.common;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The {@code amywhere.web.*} section of application.yml.
 *
 * @param allowedOrigins addresses of the web application, e.g. {@code https://example.com}
 * @param clientIpHeader header in which the hosting proxy sends the client address; empty without a proxy
 * @param serverKey secret our web server sends in {@code X-Server-Key}; only then its {@code X-Client-IP}
 *     header is trusted. Empty if there is no such server
 */
@ConfigurationProperties("amywhere.web")
record WebProperties(List<String> allowedOrigins, int requestsPerMinute, String clientIpHeader, String serverKey) {

    /** Keeps the key out of logs and error messages. */
    @Override
    public String toString() {
        return "WebProperties[allowedOrigins=" + allowedOrigins + "]";
    }
}
