package com.movilidad.transport.order.entity;

import java.util.Set;

/**
 * Ciclo de vida de una orden.
 *
 * <pre>
 * CREATED ──▶ IN_TRANSIT ──▶ DELIVERED
 *    │             │
 *    └─────────────┴────────▶ CANCELLED
 * </pre>
 *
 * DELIVERED y CANCELLED son estados finales: no admiten ninguna transicion posterior.
 */
public enum OrderStatus {

    CREATED,
    IN_TRANSIT,
    DELIVERED,
    CANCELLED;

    public Set<OrderStatus> allowedTransitions() {
        return switch (this) {
            case CREATED -> Set.of(IN_TRANSIT, CANCELLED);
            case IN_TRANSIT -> Set.of(DELIVERED, CANCELLED);
            case DELIVERED, CANCELLED -> Set.of();
        };
    }

    public boolean canTransitionTo(OrderStatus target) {
        return target != null && allowedTransitions().contains(target);
    }

    public boolean isFinal() {
        return allowedTransitions().isEmpty();
    }
}
