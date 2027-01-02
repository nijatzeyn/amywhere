package com.amywhere.common;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The {@code amywhere.web.*} section of application.yml.
 *
 * @param allowedOrigins addresses of the web application, e.g. {@code https://example.com}
 * @param clientIpHeader header in which the hosting proxy sends the client address; empty without a proxy
 */
@ConfigurationProperties("amywhere.web")
record WebProperties(List<String> allowedOrigins, int requestsPerMinute, String clientIpHeader) {
}
