package com.amywhere.common;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.amywhere.PostgresTestConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest(properties = {
    "amywhere.web.allowed-origins=https://app.example,https://www.app.example",
    "amywhere.web.requests-per-minute=2",
    "amywhere.web.client-ip-header=X-Real-IP",
    "amywhere.web.server-key=test-key"
})
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class WebConfigurationTest {

    private static final String PATH = "/v1/destinations?locale=en";

    @Autowired
    private MockMvc mvc;

    @Test
    void limitsEachClientSeparately() throws Exception {
        for (int i = 0; i < 2; i++) {
            mvc.perform(from("10.0.0.1")).andExpect(status().isOk());
        }
        mvc.perform(from("10.0.0.1").header("Origin", "https://app.example"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
                .andExpect(header().string("Retry-After", "60"))
                .andExpect(header().string("Access-Control-Allow-Origin", "https://app.example"));
        mvc.perform(from("10.0.0.2")).andExpect(status().isOk());
    }

    @Test
    void limitsVisitorsOfOurWebServer() throws Exception {
        for (int i = 0; i < 2; i++) {
            mvc.perform(from("10.0.0.5").header("X-Server-Key", "test-key").header("X-Client-IP", "1.1.1.1"))
                    .andExpect(status().isOk());
        }
        mvc.perform(from("10.0.0.5").header("X-Server-Key", "test-key").header("X-Client-IP", "1.1.1.1"))
                .andExpect(status().isTooManyRequests());
        for (int i = 0; i < 4; i++) {
            mvc.perform(from("10.0.0.5").header("X-Server-Key", "test-key")).andExpect(status().isOk());
        }
    }

    @Test
    void ignoresTheVisitorAddressWithoutTheRightKey() throws Exception {
        for (int i = 0; i < 3; i++) {
            mvc.perform(from("10.0.0.6").header("X-Server-Key", "wrong").header("X-Client-IP", "2.2.2." + i))
                    .andExpect(i < 2 ? status().isOk() : status().isTooManyRequests());
        }
    }

    @Test
    void doesNotCountPreflightRequests() throws Exception {
        for (int i = 0; i < 4; i++) {
            mvc.perform(options("/v1/budget-estimates").header("X-Real-IP", "10.0.0.3")
                            .header("Origin", "https://www.app.example")
                            .header("Access-Control-Request-Method", "POST")
                            .header("Access-Control-Request-Headers", "content-type"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Access-Control-Allow-Origin", "https://www.app.example"));
        }
    }

    @Test
    void refusesOtherOrigins() throws Exception {
        mvc.perform(from("10.0.0.4").header("Origin", "https://evil.example")).andExpect(status().isForbidden());
    }

    private static MockHttpServletRequestBuilder from(String ip) {
        return get(PATH).header("X-Real-IP", ip);
    }
}
