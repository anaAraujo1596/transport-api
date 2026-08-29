package com.movilidad.transport.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;

@Schema(name = "LoginResponse", description = "Token de acceso emitido")
public record LoginResponse(

        @Schema(description = "Token JWT a enviar en la cabecera Authorization",
                example = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJvcGVyYWRvciJ9.firma")
        String accessToken,

        @Schema(description = "Esquema de autenticacion a usar", example = "Bearer")
        String tokenType,

        @Schema(description = "Vigencia del token en segundos", example = "3600")
        long expiresIn,

        @Schema(description = "Momento en que expira", example = "2026-08-27T16:32:10Z")
        Instant expiresAt,

        @Schema(example = "operador")
        String username,

        @Schema(example = "[\"OPERADOR\"]")
        List<String> roles) {
}
