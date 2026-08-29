package com.movilidad.transport.assignment.exception;

import com.movilidad.transport.assignment.client.dto.OrderStatus;

import java.util.UUID;

/**
 * Solo una orden recien creada admite conductor: una vez en ruta, entregada o cancelada,
 * asignarla no tiene sentido.
 */
public class OrderNotAssignableException extends BusinessRuleException {

    public OrderNotAssignableException(UUID orderId, OrderStatus currentStatus) {
        super("ORDER_NOT_ASSIGNABLE",
                "La orden %s esta en estado %s; solo se puede asignar una orden en estado %s"
                        .formatted(orderId, currentStatus, OrderStatus.CREATED));
    }
}
