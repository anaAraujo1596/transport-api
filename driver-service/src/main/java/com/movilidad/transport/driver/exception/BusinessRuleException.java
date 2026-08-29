package com.movilidad.transport.driver.exception;

import org.springframework.http.HttpStatus;

/**
 * Regla de negocio incumplida, por ejemplo un dato que debe ser unico y ya esta ocupado.
 */
public class BusinessRuleException extends ApiException {

    public BusinessRuleException(String code, String message) {
        super(HttpStatus.CONFLICT, code, message);
    }
}
