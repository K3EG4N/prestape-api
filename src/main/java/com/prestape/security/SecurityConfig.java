package com.prestape.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

import java.util.List;

/**
 * Configuración central de Spring Security: API sin estado autenticada con JWT.
 *
 * <h2>Cadena de filtros (en orden)</h2>
 * <ol>
 *   <li>{@link AuthRateLimitFilter}: límite por IP en {@code /api/auth/**}.</li>
 *   <li>{@link JwtAuthenticationFilter}: valida el token y carga el usuario.</li>
 *   <li>{@link RequestLoggingFilter}: asigna {@code X-Request-Id} y registra cada petición.</li>
 *   <li>{@link IncompleteProfileFilter}: exige completar el perfil antes de usar la API.</li>
 *   <li>{@link SuspendedAccountFilter}: deja sólo lectura a las cuentas suspendidas.</li>
 * </ol>
 *
 * <h2>Autorización</h2>
 * <p>Doble capa: reglas por URL y método aquí (se evalúan antes de leer el cuerpo, así un usuario sin
 * permisos recibe 403 sin ver errores de validación) y {@code @PreAuthorize} en los controladores.</p>
 *
 * <p>También define CORS, las cabeceras de seguridad (CSP, HSTS, {@code X-Frame-Options},
 * {@code Referrer-Policy}, {@code Permissions-Policy}) y BCrypt para las contraseñas.</p>
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    /**
     * Construye la cadena de seguridad: sin sesión, sin CSRF (no hay cookies de sesión),
     * 401 sin token y 403 en JSON cuando falta el rol.
     *
     * @param http configurador de Spring Security
     * @param jwtFilter filtro de autenticación JWT
     * @return cadena de filtros
     * @throws Exception si la configuración es inválida
     */
    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, JwtAuthenticationFilter jwtFilter) throws Exception {
        http.csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/**").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                        .requestMatchers("/actuator/**").hasRole("ADMIN")
                        .requestMatchers("/v3/api-docs", "/v3/api-docs/**").hasRole(Roles.ADMIN)
                        // A01: rutas de gestión bloqueadas antes de leer/validar el cuerpo
                        // (@PreAuthorize sigue como segunda capa en los controladores).
                        .requestMatchers("/api/users", "/api/users/**", "/api/settings", "/api/settings/**")
                        .hasAnyRole(Roles.ADMIN, Roles.SUPERVISOR)
                        .requestMatchers(HttpMethod.GET, "/api/*/export", "/api/loans/options/requesters")
                        .hasAnyRole(Roles.ADMIN, Roles.SUPERVISOR)
                        .requestMatchers(HttpMethod.PUT, "/api/loans/*/pickup", "/api/loans/*/return")
                        .hasAnyRole(Roles.ADMIN, Roles.SUPERVISOR)
                        .requestMatchers(HttpMethod.POST, "/api/equipments", "/api/kits", "/api/equipment-categories")
                        .hasAnyRole(Roles.ADMIN, Roles.SUPERVISOR)
                        .requestMatchers(HttpMethod.PUT, "/api/equipments/**", "/api/kits/**", "/api/equipment-categories/**")
                        .hasAnyRole(Roles.ADMIN, Roles.SUPERVISOR)
                        .requestMatchers(HttpMethod.DELETE, "/api/equipments/**", "/api/kits/**", "/api/equipment-categories/**")
                        .hasAnyRole(Roles.ADMIN, Roles.SUPERVISOR)
                        .anyRequest().authenticated())
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
                        .accessDeniedHandler((request, response, ex) -> {
                            response.setStatus(HttpStatus.FORBIDDEN.value());
                            response.setContentType("application/json;charset=UTF-8");
                            response.getWriter().write("{\"status\":403,\"success\":false,"
                                    + "\"message\":\"No tienes permisos para esta acción\"}");
                        }))
                // A05: cabeceras de seguridad. La API sólo devuelve JSON/archivos, nunca HTML.
                .headers(h -> h
                        .contentSecurityPolicy(csp -> csp.policyDirectives(
                                "default-src 'none'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'"))
                        .frameOptions(f -> f.deny())
                        .referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                        .httpStrictTransportSecurity(hsts -> hsts.includeSubDomains(true).maxAgeInSeconds(31_536_000))
                        .permissionsPolicyHeader(p -> p.policy(
                                "camera=(), microphone=(), geolocation=(), payment=(), usb=()")))
                // A04/A07: límite de peticiones por IP en /api/auth/**.
                .addFilterBefore(new AuthRateLimitFilter(), UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(new RequestLoggingFilter(), JwtAuthenticationFilter.class)
                .addFilterAfter(new IncompleteProfileFilter(), RequestLoggingFilter.class)
                .addFilterAfter(new SuspendedAccountFilter(), IncompleteProfileFilter.class);
        return http.build();
    }

    /**
     * Permite peticiones del cliente web sólo desde los orígenes configurados.
     *
     * @param origins valor de {@code CORS_ALLOWED_ORIGINS}
     * @return configuración CORS para {@code /api/**}
     */
    @Bean
    CorsConfigurationSource corsConfigurationSource(@Value("${app.cors.allowed-origins}") List<String> origins) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(origins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        config.setExposedHeaders(List.of("Content-Disposition", "X-Request-Id"));
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    /**
     * Codificador de contraseñas BCrypt.
     *
     * @return codificador
     */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Expone el gestor de autenticación que usa {@link com.prestape.service.AuthService}.
     *
     * @param config configuración de autenticación de Spring
     * @return gestor de autenticación
     * @throws Exception si no se puede obtener
     */
    @Bean
    AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}