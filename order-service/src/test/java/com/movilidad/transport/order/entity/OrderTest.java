package com.movilidad.transport.order.entity;

import com.movilidad.transport.order.exception.InvalidStatusTransitionException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderTest {

    @Test
    @DisplayName("Una orden nueva queda en estado CREATED")
    void newOrderStartsAsCreated() {
        Order order = new Order("Toluca", "Queretaro");

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CREATED);
        assertThat(order.getOrigin()).isEqualTo("Toluca");
        assertThat(order.getDestination()).isEqualTo("Queretaro");
        assertThat(order.getId()).isNull();
    }

    @Test
    void appliesAllowedTransition() {
        Order order = new Order("Toluca", "Queretaro");

        order.changeStatusTo(OrderStatus.IN_TRANSIT);
        order.changeStatusTo(OrderStatus.DELIVERED);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.DELIVERED);
    }

    @Test
    @DisplayName("No se puede entregar una orden que no salio a ruta")
    void rejectsJumpFromCreatedToDelivered() {
        Order order = new Order("Toluca", "Queretaro");

        assertThatThrownBy(() -> order.changeStatusTo(OrderStatus.DELIVERED))
                .isInstanceOf(InvalidStatusTransitionException.class)
                .hasMessageContaining("CREATED")
                .hasMessageContaining("DELIVERED");

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CREATED);
    }

    @Test
    void rejectsAnyChangeOnFinalState() {
        Order order = new Order("Toluca", "Queretaro");
        order.changeStatusTo(OrderStatus.CANCELLED);

        assertThatThrownBy(() -> order.changeStatusTo(OrderStatus.IN_TRANSIT))
                .isInstanceOf(InvalidStatusTransitionException.class)
                .hasMessageContaining("final");
    }

    @Test
    @DisplayName("Dos ordenes sin persistir nunca son iguales entre si")
    void transientOrdersAreNotEqual() {
        Order uno = new Order("Toluca", "Queretaro");
        Order otro = new Order("Toluca", "Queretaro");

        assertThat(uno).isEqualTo(uno);
        assertThat(uno).isNotEqualTo(otro);
    }
}
