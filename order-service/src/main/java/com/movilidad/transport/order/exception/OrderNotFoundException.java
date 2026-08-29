package com.movilidad.transport.order.exception;

import org.springframework.http.HttpStatus;

import java.util.UUID;

public class OrderNotFoundException extends ApiException {

    public OrderNotFoundException(UUID id) {
        super(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "No existe una orden con el id %s".formatted(id));
    }
}
