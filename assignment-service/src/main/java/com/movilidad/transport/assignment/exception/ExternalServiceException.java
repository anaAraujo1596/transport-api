package com.movilidad.transport.assignment.exception;

import org.springframework.http.HttpStatus;

/**
 * Un servicio remoto respondio, pero con un error que este servicio no sabe interpretar.
 * <p>
 * Se traduce a 502: el fallo no esta en la peticion del cliente sino aguas abajo, y mezclarlo
 * con un 4xx propio haria que el cliente creyera que su peticion estaba mal formada.
 */
public class ExternalServiceException extends ApiException {

    public ExternalServiceException(String service, int remoteStatus, Throwable cause) {
        super(HttpStatus.BAD_GATEWAY, "EXTERNAL_SERVICE_ERROR",
                "El servicio %s respondio con estado %d".formatted(service, remoteStatus), cause);
    }
}
