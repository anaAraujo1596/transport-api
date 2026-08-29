package com.movilidad.transport.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(name = "LoginRequest", description = "Credenciales de acceso")
public record LoginRequest(

        @Schema(example = "operador")
        @NotBlank(message = "El usuario es obligatorio")
        @Size(max = 60, message = "El usuario no puede exceder {max} caracteres")
        String username,

        @Schema(example = "operador123")
        @NotBlank(message = "La contrasena es obligatoria")
        @Size(max = 100, message = "La contrasena no puede exceder {max} caracteres")
        String password) {

    /**
     * El usuario se recorta porque un espacio de mas al teclearlo no deberia impedir el acceso.
     * La contrasena no se toca: sus espacios son parte de la credencial.
     */
    public LoginRequest {
        username = username == null ? null : username.trim();
    }

    /**
     * Evita que la contrasena termine en un log o en un mensaje de error por accidente.
     */
    @Override
    public String toString() {
        return "LoginRequest{username='%s'}".formatted(username);
    }
}
