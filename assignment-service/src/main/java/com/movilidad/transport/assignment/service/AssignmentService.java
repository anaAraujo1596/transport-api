package com.movilidad.transport.assignment.service;

import com.movilidad.transport.assignment.dto.AssignmentResponse;
import com.movilidad.transport.assignment.dto.CreateAssignmentRequest;
import com.movilidad.transport.assignment.exception.AssignmentNotFoundException;
import com.movilidad.transport.assignment.exception.DriverNotActiveException;
import com.movilidad.transport.assignment.exception.DriverNotFoundException;
import com.movilidad.transport.assignment.exception.OrderAlreadyAssignedException;
import com.movilidad.transport.assignment.exception.OrderNotAssignableException;
import com.movilidad.transport.assignment.exception.OrderNotFoundException;

import java.util.UUID;

public interface AssignmentService {

    /**
     * Registra la asignacion despues de verificar contra order-service y driver-service.
     *
     * @throws OrderAlreadyAssignedException si la orden ya tiene conductor
     * @throws OrderNotFoundException        si order-service no conoce la orden
     * @throws DriverNotFoundException       si driver-service no conoce al conductor
     * @throws DriverNotActiveException      si el conductor esta dado de baja
     * @throws OrderNotAssignableException   si la orden no esta en estado CREATED
     */
    AssignmentResponse create(CreateAssignmentRequest request);

    /**
     * @throws AssignmentNotFoundException si el id no corresponde a ninguna asignacion
     */
    AssignmentResponse findById(UUID id);
}
