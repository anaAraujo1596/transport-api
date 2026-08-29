package com.movilidad.transport.assignment.client;

import com.movilidad.transport.assignment.client.dto.OrderSummary;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Optional;
import java.util.UUID;

/**
 * Consulta de ordenes contra order-service.
 */
@Component
public class OrderClient {

    static final String SERVICE = "order-service";

    private final RestClient restClient;

    public OrderClient(@Qualifier("orderRestClient") RestClient restClient) {
        this.restClient = restClient;
    }

    /**
     * @return la orden, o vacio si order-service responde 404
     * @throws com.movilidad.transport.assignment.exception.ExternalServiceException            si responde otro error
     * @throws com.movilidad.transport.assignment.exception.ExternalServiceUnavailableException si no responde
     */
    public Optional<OrderSummary> findById(UUID orderId) {
        return RemoteCalls.findOptional(SERVICE, "orden " + orderId, () -> restClient.get()
                .uri("/api/orders/{id}", orderId)
                .retrieve()
                .body(OrderSummary.class));
    }
}
