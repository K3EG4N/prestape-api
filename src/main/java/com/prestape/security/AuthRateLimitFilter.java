package com.prestape.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import com.prestape.constants.SecurityConstants;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * OWASP A04/A07: limita las peticiones a /api/auth/** por IP (ventana fija) para frenar
 * fuerza bruta, credential stuffing y registros masivos. Complementa a {@link LoginAttemptService},
 * que bloquea por email.
 */
public class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(AuthRateLimitFilter.class);
    private static final String AUTH_PATH = "/api/auth/";
    private static final int MAX_TRACKED_CLIENTS = 10_000;

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final int maxRequests;
    private final Duration window;
    private final Clock clock;

    public AuthRateLimitFilter() {
        this(SecurityConstants.AUTH_RATE_LIMIT_REQUESTS, SecurityConstants.AUTH_RATE_LIMIT_WINDOW, Clock.systemUTC());
    }

    AuthRateLimitFilter(int maxRequests, Duration window, Clock clock) {
        this.maxRequests = maxRequests;
        this.window = window;
        this.clock = clock;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith(AUTH_PATH) || "OPTIONS".equals(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        long now = clock.millis();
        if (windows.size() > MAX_TRACKED_CLIENTS) {
            windows.values().removeIf(w -> w.expired(now, window));
        }

        String client = request.getRemoteAddr();
        Window current = windows.compute(client, (key, existing) ->
                existing == null || existing.expired(now, window) ? new Window(now, 1) : existing.increment());

        if (current.count() > maxRequests) {
            long retryAfter = Math.max(1, (current.start() + window.toMillis() - now) / 1000);
            log.warn("Límite de peticiones de autenticación excedido: ip={}, uri={}", client, request.getRequestURI());
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader("Retry-After", String.valueOf(retryAfter));
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write("{\"status\":429,\"success\":false,\"code\":\"TOO_MANY_REQUESTS\","
                    + "\"message\":\"Demasiadas solicitudes. Intenta nuevamente más tarde\"}");
            return;
        }

        chain.doFilter(request, response);
    }

    private record Window(long start, int count) {
        Window increment() {
            return new Window(start, count + 1);
        }

        boolean expired(long now, Duration window) {
            return now - start >= window.toMillis();
        }
    }
}
