package com.movilidad.transport.assignment.client;

import com.movilidad.transport.assignment.client.dto.OrderStatus;
import com.movilidad.transport.assignment.client.dto.OrderSummary;
import com.movilidad.transport.assignment.exception.ExternalServiceException;
import com.movilidad.transport.assignment.exception.ExternalServiceUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * Se prueba el cliente contra un servidor simulado: interesa como reacciona a cada respuesta
 * de order-service, no que el HTTP funcione.
 */
class OrderClientTest {

    private static final UUID ORDER_ID = UUID.fromString("3f2a6c58-9c1f-4d3e-8b77-0f5b4a1c9d21");
    private static final String URL = "http://order-service.test/api/orders/" + ORDER_ID;

    private MockRestServiceServer server;
    private OrderClient orderClient;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://order-service.test");
        server = MockRestServiceServer.bindTo(builder).build();
        orderClient = new OrderClient(builder.build());
    }

    @Test
    @DisplayName("Una orden existente se devuelve con su estado")
    void returnsOrder() {
        server.expect(requestTo(URL))
                .andExpect(method(org.springframework.http.HttpMethod.GET))
                .andRespond(withSuccess("""
                        {
                          "id": "%s",
                          "status": "CREATED",
                          "origin": "Toluca",
                          "destination": "Queretaro",
                          "createdAt": "2026-08-27T15:32:10Z",
                          "updatedAt": "2026-08-27T15:32:10Z"
                        }""".formatted(ORDER_ID), MediaType.APPLICATION_JSON));

        Optional<OrderSummary> orden = orderClient.findById(ORDER_ID);

        assertThat(orden).isPresent().get()
                .satisfies(summary -> {
                    assertThat(summary.id()).isEqualTo(ORDER_ID);
                    assertThat(summary.status()).isEqualTo(OrderStatus.CREATED);
                    assertThat(summary.isAssignable()).isTrue();
                });
        server.verify();
    }

    @Test
    @DisplayName("Un 404 significa que la orden no existe, no que la llamada fallo")
    void returnsEmptyOnNotFound() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThat(orderClient.findById(ORDER_ID)).isEmpty();
        server.verify();
    }

    @Test
    @DisplayName("Un 500 remoto se traduce a error de integracion")
    void failsOnRemoteServerError() {
        server.expect(requestTo(URL)).andRespond(withServerError());

        assertThatThrownBy(() -> orderClient.findById(ORDER_ID))
                .isInstanceOf(ExternalServiceException.class)
                .hasMessageContaining("order-service")
                .hasMessageContaining("500");
    }

    @Test
    @DisplayName("Un token rechazado aguas abajo no se disfraza de dato faltante")
    void failsOnRemoteUnauthorized() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatThrownBy(() -> orderClient.findById(ORDER_ID))
                .isInstanceOf(ExternalServiceException.class)
                .hasMessageContaining("401");
    }

    @Test
    @DisplayName("Si no se puede contactar al servicio se reporta como no disponible")
    void failsWhenServiceIsUnreachable() {
        server.expect(requestTo(URL))
                .andRespond(request -> {
                    throw new java.net.ConnectException("Connection refused");
                });

        assertThatThrownBy(() -> orderClient.findById(ORDER_ID))
                .isInstanceOf(ExternalServiceUnavailableException.class)
                .hasMessageContaining("order-service");
    }
}
