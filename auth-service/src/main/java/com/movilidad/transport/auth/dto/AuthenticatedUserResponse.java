package com.movilidad.transport.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * Identidad que el servicio reconoce en el token recibido. Sirve para comprobar que un token
 * sigue siendo valido y con que roles.
 */
@Schema(name = "AuthenticatedUserResponse", description = "Usuario asociado al token recibido")
public record AuthenticatedUserResponse(

        @Schema(example = "operador")
        String username,

        @Schema(example = "[\"OPERADOR\"]")
        List<String> roles) {
}
