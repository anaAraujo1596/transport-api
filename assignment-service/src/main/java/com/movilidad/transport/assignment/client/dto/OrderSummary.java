package com.movilidad.transport.assignment.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

/**
 * Vista minima de una orden: solo lo que hace falta para decidir si admite asignacion.
 * El resto de campos que devuelva order-service se ignora a proposito.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderSummary(UUID id, OrderStatus status) {

    public boolean isAssignable() {
        return status == OrderStatus.CREATED;
    }
}
