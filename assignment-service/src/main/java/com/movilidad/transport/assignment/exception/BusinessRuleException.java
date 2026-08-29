package com.movilidad.transport.assignment.exception;

import org.springframework.http.HttpStatus;

/**
 * Regla de negocio incumplida: la asignacion es posible en teoria pero el estado actual
 * de la orden o del conductor no la permite.
 */
public class BusinessRuleException extends ApiException {

    public BusinessRuleException(String code, String message) {
        super(HttpStatus.CONFLICT, code, message);
    }
}
