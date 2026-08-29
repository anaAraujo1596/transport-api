package com.movilidad.transport.order.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

class OrderStatusTest {

    @ParameterizedTest(name = "{0} -> {1} permitido")
    @CsvSource({
            "CREATED, IN_TRANSIT",
            "CREATED, CANCELLED",
            "IN_TRANSIT, DELIVERED",
            "IN_TRANSIT, CANCELLED"
    })
    void allowsValidTransitions(OrderStatus current, OrderStatus target) {
        assertThat(current.canTransitionTo(target)).isTrue();
    }

    @ParameterizedTest(name = "{0} -> {1} rechazado")
    @CsvSource({
            "CREATED, DELIVERED",
            "CREATED, CREATED",
            "IN_TRANSIT, CREATED",
            "DELIVERED, IN_TRANSIT",
            "DELIVERED, CANCELLED",
            "CANCELLED, IN_TRANSIT",
            "CANCELLED, DELIVERED"
    })
    void rejectsInvalidTransitions(OrderStatus current, OrderStatus target) {
        assertThat(current.canTransitionTo(target)).isFalse();
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatus.class, names = {"DELIVERED", "CANCELLED"})
    @DisplayName("DELIVERED y CANCELLED son estados finales")
    void finalStatesHaveNoTransitions(OrderStatus status) {
        assertThat(status.isFinal()).isTrue();
        assertThat(status.allowedTransitions()).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatus.class, names = {"CREATED", "IN_TRANSIT"})
    void activeStatesAreNotFinal(OrderStatus status) {
        assertThat(status.isFinal()).isFalse();
    }

    @Test
    void nullTargetIsNeverAllowed() {
        assertThat(OrderStatus.CREATED.canTransitionTo(null)).isFalse();
    }
}
