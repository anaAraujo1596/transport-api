package com.movilidad.transport.driver.exception;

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
                example = "DUPLICATE_LICENSE_NUMBER")
        String code,

        @Schema(description = "Mensaje legible del problema",
                example = "Ya existe un conductor con la licencia ABC123456")
        String message,

        @Schema(description = "Ruta que provoco el error", example = "/api/drivers")
        String path,

        @Schema(description = "Identificador de la peticion, util para rastrear el error en los logs",
                example = "6f1c9a12-5d0e-4e7a-9a02-2d3f0f6a11bc")
        String correlationId,

        @Schema(description = "Detalle por campo, presente solo en errores de validacion")
        List<FieldViolation> violations) {

    @Schema(name = "FieldViolation", description = "Campo que no cumple una restriccion")
    public record FieldViolation(

            @Schema(example = "licenseNumber")
            String field,

            @Schema(example = "El numero de licencia es obligatorio")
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
