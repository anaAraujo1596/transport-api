package com.movilidad.transport.assignment.exception;

import org.springframework.http.HttpStatus;

/**
 * El archivo recibido no cumple alguna de las reglas de aceptacion: extension, tipo de
 * contenido, contenido real o archivo vacio.
 */
public class InvalidAttachmentException extends ApiException {

    public InvalidAttachmentException(String message) {
        super(HttpStatus.BAD_REQUEST, "INVALID_ATTACHMENT", message);
    }
}
