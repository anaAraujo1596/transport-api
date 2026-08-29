package com.movilidad.transport.driver.exception;

import org.springframework.http.HttpStatus;

import java.util.UUID;

public class DriverNotFoundException extends ApiException {

    public DriverNotFoundException(UUID id) {
        super(HttpStatus.NOT_FOUND, "DRIVER_NOT_FOUND", "No existe un conductor con el id %s".formatted(id));
    }
}
