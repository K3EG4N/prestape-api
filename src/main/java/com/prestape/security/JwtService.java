package com.prestape.security;

import com.prestape.constants.SecurityConstants;
import com.prestape.dto.CustomUserDetails;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * Emisión y validación de tokens JWT firmados con HMAC-SHA.
 *
 * <p>El token lleva el email como {@code sub}, el id y los roles del usuario, el emisor
 * {@code prestape-api} y una expiración ({@code JWT_EXPIRATION_MS}, 8 h por defecto). Al validar se
 * exige la firma, el emisor y que no haya expirado, con 30 s de tolerancia de reloj.</p>
 *
 * <p>{@code JWT_SECRET} debe tener al menos 32 bytes; con menos, la aplicación no arranca.</p>
 */
@Service
public class JwtService {

    private final SecretKey key;
    private final long expirationMs;

    public JwtService(@Value("${jwt.secret}") String secret,
                      @Value("${jwt.expiration-ms}") long expirationMs) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = expirationMs;
    }

    /**
     * Genera un token para un usuario autenticado.
     *
     * @param user usuario
     * @return token compacto
     */
    public String generateToken(CustomUserDetails user) {
        Date now = new Date();
        return Jwts.builder()
                .issuer(SecurityConstants.JWT_ISSUER)
                .subject(user.getUsername())
                .claim("userId", user.getId())
                .claim("roles", user.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority).toList())
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expirationMs))
                .signWith(key)
                .compact();
    }

    /**
     * Verifica la firma y devuelve el email del token.
     *
     * @param token token recibido
     * @return email ({@code sub})
     */
    public String extractEmail(String token) {
        return parse(token).getSubject();
    }

    /**
     * Comprueba que el token pertenezca al usuario y no haya expirado.
     *
     * @param token token recibido
     * @param user usuario cargado desde la base de datos
     * @return {@code true} si es válido
     */
    public boolean isValid(String token, UserDetails user) {
        Claims claims = parse(token);
        return claims.getSubject().equals(user.getUsername())
                && claims.getExpiration().after(new Date());
    }

    private Claims parse(String token) {
        return Jwts.parser().verifyWith(key)
                .requireIssuer(SecurityConstants.JWT_ISSUER)
                .clockSkewSeconds(30)
                .build()
                .parseSignedClaims(token).getPayload();
    }
}