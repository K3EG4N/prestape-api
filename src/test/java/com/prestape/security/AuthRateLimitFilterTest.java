package com.prestape.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

@DisplayName("Seguridad: límite de peticiones en /api/auth por IP")
class AuthRateLimitFilterTest {

    private static MockHttpServletResponse call(AuthRateLimitFilter filter, String uri, String ip) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", uri);
        request.setRemoteAddr(ip);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }

    @Test
    @DisplayName("Responde 429 al superar el límite y lo reinicia en la siguiente ventana")
    void limitsRequestsPerIp() throws Exception {
        Instant start = Instant.parse("2026-11-29T15:00:00Z");
        Clock[] clock = {Clock.fixed(start, ZoneOffset.UTC)};
        AuthRateLimitFilter filter = new AuthRateLimitFilter(3, Duration.ofMinutes(1), new Clock() {
            @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return clock[0].instant(); }
        });

        for (int i = 0; i < 3; i++) {
            assertThat(call(filter, "/api/auth/login", "10.0.0.1").getStatus()).isEqualTo(200);
        }
        MockHttpServletResponse blocked = call(filter, "/api/auth/login", "10.0.0.1");
        assertThat(blocked.getStatus()).isEqualTo(429);
        assertThat(blocked.getHeader("Retry-After")).isNotNull();

        assertThat(call(filter, "/api/auth/login", "10.0.0.2").getStatus()).isEqualTo(200);
        assertThat(call(filter, "/api/loans", "10.0.0.1").getStatus()).isEqualTo(200);

        clock[0] = Clock.fixed(start.plus(Duration.ofSeconds(61)), ZoneOffset.UTC);
        assertThat(call(filter, "/api/auth/login", "10.0.0.1").getStatus()).isEqualTo(200);
    }
}
