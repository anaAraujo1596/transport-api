package com.movilidad.transport.driver.service;

import com.movilidad.transport.driver.dto.CreateDriverRequest;
import com.movilidad.transport.driver.dto.DriverResponse;
import com.movilidad.transport.driver.exception.DriverNotFoundException;
import com.movilidad.transport.driver.exception.DuplicateLicenseNumberException;

import java.util.List;
import java.util.UUID;

/**
 * Operaciones de negocio sobre los conductores de la flota.
 */
public interface DriverService {

    /**
     * @throws DuplicateLicenseNumberException si el numero de licencia ya esta registrado
     */
    DriverResponse create(CreateDriverRequest request);

    /**
     * @throws DriverNotFoundException si el id no corresponde a ningun conductor
     */
    DriverResponse findById(UUID id);

    /**
     * Conductores activos ordenados por nombre. Es la lista que consulta el area de operacion
     * para asignar una orden.
     */
    List<DriverResponse> findActive();
}
