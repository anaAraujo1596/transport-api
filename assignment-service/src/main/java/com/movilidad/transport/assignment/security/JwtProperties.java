package com.movilidad.transport.assignment.security;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Parametros de firma y vigencia del token. Se cargan desde el prefijo {@code security.jwt}
 * y deben coincidir con los del auth-service para que el token sea aceptado.
 */
@Validated
@ConfigurationProperties(prefix = "security.jwt")
public record JwtProperties(

        /* Clave HMAC. Debe tener al menos 32 bytes para HS256. */
        @NotBlank @Size(min = 32) String secret,

        @NotBlank String issuer,

        Duration expiration) {

    public JwtProperties {
        if (expiration == null) {
            expiration = Duration.ofHours(1);
        }
    }
}
