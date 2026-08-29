package com.movilidad.transport.order.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = "clave-solo-para-pruebas-order-service-0123456789";
    private static final String ISSUER = "transport-api-test";

    private final JwtService jwtService = serviceWith(SECRET, ISSUER, Duration.ofMinutes(30));

    @Test
    @DisplayName("El token generado conserva el subject y los roles")
    void generatesAndParsesToken() {
        String token = jwtService.generateToken("operador@movilidad.com", List.of("ADMIN", "OPERADOR"));

        Claims claims = jwtService.parse(token);

        assertThat(claims.getSubject()).isEqualTo("operador@movilidad.com");
        assertThat(claims.getIssuer()).isEqualTo(ISSUER);
        assertThat(jwtService.extractRoles(claims)).containsExactly("ADMIN", "OPERADOR");
        assertThat(claims.getExpiration()).isAfter(claims.getIssuedAt());
    }

    @Test
    @DisplayName("Un token firmado con otra clave se rechaza")
    void rejectsTokenSignedWithAnotherKey() {
        JwtService otroEmisor = serviceWith("otra-clave-distinta-de-al-menos-32-caracteres", ISSUER, Duration.ofMinutes(30));
        String token = otroEmisor.generateToken("intruso", List.of("ADMIN"));

        assertThatThrownBy(() -> jwtService.parse(token)).isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("Un token de otro emisor se rechaza")
    void rejectsTokenFromAnotherIssuer() {
        JwtService otroEmisor = serviceWith(SECRET, "otro-emisor", Duration.ofMinutes(30));
        String token = otroEmisor.generateToken("usuario", List.of("OPERADOR"));

        assertThatThrownBy(() -> jwtService.parse(token)).isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("Un token vencido se rechaza")
    void rejectsExpiredToken() {
        JwtService vencido = serviceWith(SECRET, ISSUER, Duration.ofSeconds(-60));
        String token = vencido.generateToken("usuario", List.of("OPERADOR"));

        assertThatThrownBy(() -> jwtService.parse(token)).isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    @DisplayName("Sin claim de roles la lista queda vacia")
    void returnsEmptyRolesWhenClaimIsAbsent() {
        String token = jwtService.generateToken("usuario", List.of());

        assertThat(jwtService.extractRoles(jwtService.parse(token))).isEmpty();
    }

    private static JwtService serviceWith(String secret, String issuer, Duration expiration) {
        return new JwtService(new JwtProperties(secret, issuer, expiration));
    }
}
