package com.movilidad.transport.order.exception;

import com.movilidad.transport.order.entity.OrderStatus;

/**
 * Se lanza cuando se intenta llevar una orden a un estado que su estado actual no permite.
 */
public class InvalidStatusTransitionException extends BusinessRuleException {

    public InvalidStatusTransitionException(OrderStatus current, OrderStatus target) {
        super("INVALID_STATUS_TRANSITION", buildMessage(current, target));
    }

    private static String buildMessage(OrderStatus current, OrderStatus target) {
        if (current.isFinal()) {
            return "La orden esta en estado %s, que es final y no admite cambios".formatted(current);
        }
        return "No se puede pasar de %s a %s. Transiciones permitidas: %s"
                .formatted(current, target, current.allowedTransitions());
    }
}
