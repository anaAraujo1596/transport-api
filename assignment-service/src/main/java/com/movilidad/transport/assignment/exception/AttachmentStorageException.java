package com.movilidad.transport.assignment.exception;

import org.springframework.http.HttpStatus;

/**
 * No se pudo escribir o borrar el archivo en el directorio de adjuntos: disco lleno, permisos
 * o ruta inaccesible. Es un problema del servicio, no de la peticion.
 */
public class AttachmentStorageException extends ApiException {

    public AttachmentStorageException(String message, Throwable cause) {
        super(HttpStatus.INTERNAL_SERVER_ERROR, "ATTACHMENT_STORAGE_ERROR", message, cause);
    }
}
