package com.movilidad.transport.assignment.service;

import com.movilidad.transport.assignment.client.DriverClient;
import com.movilidad.transport.assignment.client.OrderClient;
import com.movilidad.transport.assignment.client.dto.DriverSummary;
import com.movilidad.transport.assignment.client.dto.OrderSummary;
import com.movilidad.transport.assignment.dto.AssignmentResponse;
import com.movilidad.transport.assignment.dto.CreateAssignmentRequest;
import com.movilidad.transport.assignment.entity.Assignment;
import com.movilidad.transport.assignment.exception.AssignmentNotFoundException;
import com.movilidad.transport.assignment.exception.DriverNotActiveException;
import com.movilidad.transport.assignment.exception.DriverNotFoundException;
import com.movilidad.transport.assignment.exception.OrderAlreadyAssignedException;
import com.movilidad.transport.assignment.exception.OrderNotAssignableException;
import com.movilidad.transport.assignment.exception.OrderNotFoundException;
import com.movilidad.transport.assignment.mapper.AssignmentMapper;
import com.movilidad.transport.assignment.repository.AssignmentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AssignmentServiceImpl implements AssignmentService {

    private static final Logger log = LoggerFactory.getLogger(AssignmentServiceImpl.class);

    private final AssignmentRepository assignmentRepository;
    private final AssignmentMapper assignmentMapper;
    private final OrderClient orderClient;
    private final DriverClient driverClient;

    public AssignmentServiceImpl(AssignmentRepository assignmentRepository,
                                 AssignmentMapper assignmentMapper,
                                 OrderClient orderClient,
                                 DriverClient driverClient) {
        this.assignmentRepository = assignmentRepository;
        this.assignmentMapper = assignmentMapper;
        this.orderClient = orderClient;
        this.driverClient = driverClient;
    }

    /**
     * El orden de las verificaciones no es casual: primero la comprobacion local, que es barata
     * y descarta el caso mas comun, y despues las remotas. Asi una orden ya asignada no gasta
     * dos llamadas de red.
     * <p>
     * El metodo no abre una transaccion propia a proposito. Solo hay una escritura y el
     * {@code save} del repositorio ya es transaccional; envolver todo obligaria a sostener una
     * conexion de base mientras se espera a dos servicios remotos, que es la forma habitual de
     * agotar el pool. Frente a dos peticiones simultaneas para la misma orden, quien protege es
     * la restriccion unica sobre order_id.
     */
    @Override
    public AssignmentResponse create(CreateAssignmentRequest request) {
        UUID orderId = request.orderId();
        UUID driverId = request.driverId();

        if (assignmentRepository.existsByOrderId(orderId)) {
            throw new OrderAlreadyAssignedException(orderId);
        }

        OrderSummary order = orderClient.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));

        DriverSummary driver = driverClient.findById(driverId)
                .orElseThrow(() -> new DriverNotFoundException(driverId));

        if (!driver.active()) {
            throw new DriverNotActiveException(driverId);
        }

        if (!order.isAssignable()) {
            throw new OrderNotAssignableException(orderId, order.status());
        }

        Assignment assignment = assignmentRepository.save(new Assignment(orderId, driverId));

        log.info("Asignacion creada id={} orden={} conductor={}",
                assignment.getId(), orderId, driverId);

        return assignmentMapper.toResponse(assignment);
    }

    @Override
    @Transactional(readOnly = true)
    public AssignmentResponse findById(UUID id) {
        return assignmentRepository.findById(id)
                .map(assignmentMapper::toResponse)
                .orElseThrow(() -> new AssignmentNotFoundException(id));
    }
}
