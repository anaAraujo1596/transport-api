package com.movilidad.transport.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Datos necesarios para dar de alta una orden. El estado no se recibe: toda orden nace
 * en CREATED.
 */
@Schema(name = "CreateOrderRequest", description = "Alta de una orden de transporte")
public record CreateOrderRequest(

        @Schema(description = "Punto de recoleccion", example = "Av. Insurgentes Sur 1602, CDMX")
        @NotBlank(message = "El origen es obligatorio")
        @Size(min = 3, max = 150, message = "El origen debe tener entre {min} y {max} caracteres")
        String origin,

        @Schema(description = "Punto de entrega", example = "Blvd. Manuel Avila Camacho 5, Naucalpan")
        @NotBlank(message = "El destino es obligatorio")
        @Size(min = 3, max = 150, message = "El destino debe tener entre {min} y {max} caracteres")
        String destination) {

    /**
     * Normaliza los espacios sobrantes que suelen llegar desde los formularios.
     */
    public CreateOrderRequest {
        origin = origin == null ? null : origin.trim();
        destination = destination == null ? null : destination.trim();
    }
}
