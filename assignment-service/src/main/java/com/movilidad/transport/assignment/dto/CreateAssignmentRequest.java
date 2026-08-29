package com.movilidad.transport.assignment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/**
 * Peticion de asignacion. Las validaciones de negocio (que existan, que el conductor este
 * activo y que la orden siga en CREATED) no caben aqui: dependen del estado remoto.
 */
@Schema(name = "CreateAssignmentRequest", description = "Asignacion de un conductor a una orden")
public record CreateAssignmentRequest(

        @Schema(description = "Orden a asignar", example = "3f2a6c58-9c1f-4d3e-8b77-0f5b4a1c9d21")
        @NotNull(message = "El id de la orden es obligatorio")
        UUID orderId,

        @Schema(description = "Conductor que atendera la orden", example = "9b7c1e44-2f30-4a86-9c0d-5b2e8f7a3d10")
        @NotNull(message = "El id del conductor es obligatorio")
        UUID driverId) {
}
