package com.movilidad.transport.assignment.exception;

import org.springframework.http.HttpStatus;

import java.util.UUID;

/**
 * order-service respondio 404 para la orden solicitada.
 */
public class OrderNotFoundException extends ApiException {

    public OrderNotFoundException(UUID orderId) {
        super(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "No existe una orden con el id %s".formatted(orderId));
    }
}
