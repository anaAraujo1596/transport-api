package com.movilidad.transport.assignment.exception;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.List;

/**
 * Cuerpo unico de error de la API. Se devuelve tanto desde el @RestControllerAdvice
 * como desde los handlers de Spring Security.
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
@Schema(name = "ApiError", description = "Respuesta estandar de error")
public record ApiError(

        @Schema(description = "Momento en que se genero el error", example = "2026-08-27T15:32:10.114Z")
        Instant timestamp,

        @Schema(description = "Codigo HTTP", example = "409")
        int status,

        @Schema(description = "Descripcion del codigo HTTP", example = "Conflict")
        String error,

        @Schema(description = "Codigo interno de error, estable para el cliente",
                example = "ORDER_NOT_ASSIGNABLE")
        String code,

        @Schema(description = "Mensaje legible del problema",
                example = "La orden 3f2a6c58-9c1f-4d3e-8b77-0f5b4a1c9d21 esta en estado IN_TRANSIT")
        String message,

        @Schema(description = "Ruta que provoco el error", example = "/api/assignments")
        String path,

        @Schema(description = "Identificador de la peticion; el mismo viaja a order-service y driver-service",
                example = "6f1c9a12-5d0e-4e7a-9a02-2d3f0f6a11bc")
        String correlationId,

        @Schema(description = "Detalle por campo, presente solo en errores de validacion")
        List<FieldViolation> violations) {

    @Schema(name = "FieldViolation", description = "Campo que no cumple una restriccion")
    public record FieldViolation(

            @Schema(example = "driverId")
            String field,

            @Schema(example = "El id del conductor es obligatorio")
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
