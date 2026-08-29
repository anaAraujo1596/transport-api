package com.movilidad.transport.order.mapper;

import com.movilidad.transport.order.dto.CreateOrderRequest;
import com.movilidad.transport.order.dto.OrderResponse;
import com.movilidad.transport.order.entity.Order;
import com.movilidad.transport.order.entity.OrderStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Se prueba contra la implementacion que genera MapStruct en tiempo de compilacion.
 */
class OrderMapperTest {

    private final OrderMapper mapper = new OrderMapperImpl();

    @Test
    @DisplayName("El alta produce una orden en CREATED sin id ni fechas")
    void mapsRequestToEntity() {
        Order order = mapper.toEntity(new CreateOrderRequest("Toluca", "Queretaro"));

        assertThat(order.getOrigin()).isEqualTo("Toluca");
        assertThat(order.getDestination()).isEqualTo("Queretaro");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CREATED);
        assertThat(order.getId()).isNull();
        assertThat(order.getCreatedAt()).isNull();
    }

    @Test
    void mapsEntityToResponse() {
        UUID id = UUID.fromString("3f2a6c58-9c1f-4d3e-8b77-0f5b4a1c9d21");
        Instant creacion = Instant.parse("2026-08-27T15:32:10Z");
        Order order = persistedOrder(id, creacion);
        order.changeStatusTo(OrderStatus.IN_TRANSIT);

        OrderResponse response = mapper.toResponse(order);

        assertThat(response.id()).isEqualTo(id);
        assertThat(response.status()).isEqualTo(OrderStatus.IN_TRANSIT);
        assertThat(response.origin()).isEqualTo("Toluca");
        assertThat(response.destination()).isEqualTo("Queretaro");
        assertThat(response.createdAt()).isEqualTo(creacion);
        assertThat(response.updatedAt()).isEqualTo(creacion);
    }

    @Test
    void mapsEntityList() {
        Order primera = persistedOrder(UUID.randomUUID(), Instant.parse("2026-08-27T15:32:10Z"));
        Order segunda = persistedOrder(UUID.randomUUID(), Instant.parse("2026-08-27T16:00:00Z"));

        List<OrderResponse> responses = mapper.toResponseList(List.of(primera, segunda));

        assertThat(responses).hasSize(2)
                .extracting(OrderResponse::id)
                .containsExactly(primera.getId(), segunda.getId());
    }

    @Test
    void mapsNullToNull() {
        assertThat(mapper.toResponse(null)).isNull();
    }

    /**
     * Simula el estado en que queda una orden despues de persistirla: id y auditoria asignados
     * por Hibernate, que en un test unitario no interviene.
     */
    private static Order persistedOrder(UUID id, Instant timestamp) {
        Order order = new Order("Toluca", "Queretaro");
        ReflectionTestUtils.setField(order, "id", id);
        ReflectionTestUtils.setField(order, "createdAt", timestamp);
        ReflectionTestUtils.setField(order, "updatedAt", timestamp);
        return order;
    }
}
