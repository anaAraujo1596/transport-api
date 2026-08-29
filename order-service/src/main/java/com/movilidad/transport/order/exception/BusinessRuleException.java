package com.movilidad.transport.order.exception;

import org.springframework.http.HttpStatus;

/**
 * Regla de negocio incumplida, por ejemplo una transicion de estado no permitida.
 */
public class BusinessRuleException extends ApiException {

    public BusinessRuleException(String code, String message) {
        super(HttpStatus.CONFLICT, code, message);
    }
}
