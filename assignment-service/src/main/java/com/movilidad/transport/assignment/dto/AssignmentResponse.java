package com.movilidad.transport.assignment.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(name = "AssignmentResponse", description = "Asignacion registrada")
public record AssignmentResponse(

        @Schema(example = "c41d8a90-6b2e-4f15-8a77-1d0e9c4b7f32")
        UUID id,

        @Schema(example = "3f2a6c58-9c1f-4d3e-8b77-0f5b4a1c9d21")
        UUID orderId,

        @Schema(example = "9b7c1e44-2f30-4a86-9c0d-5b2e8f7a3d10")
        UUID driverId,

        @Schema(example = "2026-08-27T15:32:10.114Z")
        Instant createdAt) {
}
