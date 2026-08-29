package com.movilidad.transport.order.dto;

import com.movilidad.transport.order.entity.OrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/**
 * Nuevo estado solicitado para una orden. La validacion del flujo entre estados no vive aqui,
 * sino en la entidad, porque depende del estado actual de la orden.
 */
@Schema(name = "UpdateOrderStatusRequest", description = "Cambio de estado de una orden")
public record UpdateOrderStatusRequest(

        @Schema(description = "Estado destino", example = "IN_TRANSIT")
        @NotNull(message = "El estado es obligatorio")
        OrderStatus status) {
}
