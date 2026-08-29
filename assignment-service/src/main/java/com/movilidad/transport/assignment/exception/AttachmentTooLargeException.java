package com.movilidad.transport.assignment.exception;

import org.springframework.http.HttpStatus;

/**
 * El archivo excede el tamano maximo configurado. Se responde 413 y no 400 porque el problema
 * es el tamano, no la forma de la peticion.
 */
public class AttachmentTooLargeException extends ApiException {

    public AttachmentTooLargeException(long sizeInBytes, long maxInBytes) {
        super(HttpStatus.PAYLOAD_TOO_LARGE, "ATTACHMENT_TOO_LARGE",
                "El archivo pesa %d KB y el maximo permitido es %d KB"
                        .formatted(sizeInBytes / 1024, maxInBytes / 1024));
    }

    public AttachmentTooLargeException(String message) {
        super(HttpStatus.PAYLOAD_TOO_LARGE, "ATTACHMENT_TOO_LARGE", message);
    }
}
