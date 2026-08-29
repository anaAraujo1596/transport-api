package com.movilidad.transport.assignment.exception;

import java.util.UUID;

/**
 * Un conductor dado de baja no puede recibir ordenes nuevas.
 */
public class DriverNotActiveException extends BusinessRuleException {

    public DriverNotActiveException(UUID driverId) {
        super("DRIVER_NOT_ACTIVE",
                "El conductor %s esta inactivo y no puede recibir asignaciones".formatted(driverId));
    }
}
