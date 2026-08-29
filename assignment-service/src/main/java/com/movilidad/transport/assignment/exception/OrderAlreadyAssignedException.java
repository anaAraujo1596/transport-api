package com.movilidad.transport.assignment.exception;

import java.util.UUID;

/**
 * Una orden solo puede tener un conductor asignado.
 */
public class OrderAlreadyAssignedException extends BusinessRuleException {

    public OrderAlreadyAssignedException(UUID orderId) {
        super("ORDER_ALREADY_ASSIGNED", "La orden %s ya tiene un conductor asignado".formatted(orderId));
    }
}
