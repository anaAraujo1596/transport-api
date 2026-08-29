package com.movilidad.transport.auth.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.List;

/**
 * Emision y verificacion de tokens JWT firmados con HMAC-SHA256.
 * <p>
 * El formato del token es el contrato con los demas servicios: subject con el usuario, claim
 * {@code roles} con la lista de roles sin el prefijo ROLE_, y el issuer configurado. Cambiar
 * cualquiera de esos tres obliga a cambiar los cuatro servicios a la vez.
 */
@Component
public class JwtService {

    static final String ROLES_CLAIM = "roles";

    private final JwtProperties properties;
    private final SecretKey signingKey;

    public JwtService(JwtProperties properties) {
        this.properties = properties;
        this.signingKey = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
    }

    public String generateToken(String subject, Collection<String> roles) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(subject)
                .issuer(properties.issuer())
                .claim(ROLES_CLAIM, List.copyOf(roles))
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(properties.expiration())))
                .signWith(signingKey)
                .compact();
    }

    /**
     * @throws JwtException si la firma, el emisor o la vigencia no son validos
     */
    public Claims parse(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .requireIssuer(properties.issuer())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * Lee el claim {@code roles} tolerando que llegue como lista o como cadena separada por comas.
     */
    public List<String> extractRoles(Claims claims) {
        Object raw = claims.get(ROLES_CLAIM);
        if (raw instanceof Collection<?> values) {
            return values.stream().map(String::valueOf).toList();
        }
        if (raw instanceof String value) {
            return Arrays.stream(value.split(","))
                    .map(String::trim)
                    .filter(role -> !role.isEmpty())
                    .toList();
        }
        return List.of();
    }

    public Duration expiration() {
        return properties.expiration();
    }
}
