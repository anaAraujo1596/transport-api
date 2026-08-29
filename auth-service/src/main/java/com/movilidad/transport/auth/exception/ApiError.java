package com.movilidad.transport.auth.exception;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.List;

/**
 * Cuerpo unico de error de la API, con el mismo formato que el resto de servicios.
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
@Schema(name = "ApiError", description = "Respuesta estandar de error")
public record ApiError(

        @Schema(example = "2026-08-27T15:32:10.114Z")
        Instant timestamp,

        @Schema(example = "401")
        int status,

        @Schema(example = "Unauthorized")
        String error,

        @Schema(description = "Codigo interno de error, estable para el cliente",
                example = "INVALID_CREDENTIALS")
        String code,

        @Schema(example = "Usuario o contrasena incorrectos")
        String message,

        @Schema(example = "/auth/login")
        String path,

        @Schema(example = "6f1c9a12-5d0e-4e7a-9a02-2d3f0f6a11bc")
        String correlationId,

        @Schema(description = "Detalle por campo, presente solo en errores de validacion")
        List<FieldViolation> violations) {

    @Schema(name = "FieldViolation", description = "Campo que no cumple una restriccion")
    public record FieldViolation(

            @Schema(example = "username")
            String field,

            @Schema(example = "El usuario es obligatorio")
            String message,

            @Schema(example = "")
            Object rejectedValue) {
    }

    public static ApiError of(HttpStatus status, String code, String message, String path, String correlationId) {
        return new ApiError(Instant.now(), status.value(), status.getReasonPhrase(),
                code, message, path, correlationId, List.of());
    }

    public ApiError withViolations(List<FieldViolation> violations) {
        return new ApiError(timestamp, status, error, code, message, path, correlationId, violations);
    }
}
