package com.movilidad.transport.assignment.exception;

import org.springframework.http.HttpStatus;

import java.util.UUID;

/**
 * driver-service respondio 404 para el conductor solicitado.
 */
public class DriverNotFoundException extends ApiException {

    public DriverNotFoundException(UUID driverId) {
        super(HttpStatus.NOT_FOUND, "DRIVER_NOT_FOUND", "No existe un conductor con el id %s".formatted(driverId));
    }
}
