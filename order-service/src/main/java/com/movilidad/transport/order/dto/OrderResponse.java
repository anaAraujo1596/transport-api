package com.movilidad.transport.order.dto;

import com.movilidad.transport.order.entity.OrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(name = "OrderResponse", description = "Representacion publica de una orden de transporte")
public record OrderResponse(

        @Schema(example = "3f2a6c58-9c1f-4d3e-8b77-0f5b4a1c9d21")
        UUID id,

        @Schema(example = "CREATED")
        OrderStatus status,

        @Schema(example = "Av. Insurgentes Sur 1602, CDMX")
        String origin,

        @Schema(example = "Blvd. Manuel Avila Camacho 5, Naucalpan")
        String destination,

        @Schema(example = "2026-08-27T15:32:10.114Z")
        Instant createdAt,

        @Schema(example = "2026-08-27T15:40:02.007Z")
        Instant updatedAt) {
}
