package com.movilidad.transport.driver.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

@Schema(name = "DriverResponse", description = "Representacion publica de un conductor")
public record DriverResponse(

        @Schema(example = "9b7c1e44-2f30-4a86-9c0d-5b2e8f7a3d10")
        UUID id,

        @Schema(example = "Maria Fernanda Lopez Rios")
        String name,

        @Schema(example = "CDMX-A1234567")
        String licenseNumber,

        @Schema(description = "Indica si el conductor puede recibir asignaciones", example = "true")
        boolean active) {
}
