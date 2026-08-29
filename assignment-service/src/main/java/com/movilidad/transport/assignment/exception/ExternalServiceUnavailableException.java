package com.movilidad.transport.assignment.exception;

import org.springframework.http.HttpStatus;

/**
 * No se pudo hablar con el servicio remoto: esta caido, no resuelve o agoto el tiempo de espera.
 * <p>
 * Se traduce a 503 porque, a diferencia del 502, reintentar mas tarde tiene sentido.
 */
public class ExternalServiceUnavailableException extends ApiException {

    public ExternalServiceUnavailableException(String service, Throwable cause) {
        super(HttpStatus.SERVICE_UNAVAILABLE, "EXTERNAL_SERVICE_UNAVAILABLE",
                "El servicio %s no esta disponible en este momento".formatted(service), cause);
    }
}
