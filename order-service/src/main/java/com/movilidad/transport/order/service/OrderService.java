package com.movilidad.transport.order.service;

import com.movilidad.transport.order.dto.CreateOrderRequest;
import com.movilidad.transport.order.dto.OrderFilter;
import com.movilidad.transport.order.dto.OrderResponse;
import com.movilidad.transport.order.dto.UpdateOrderStatusRequest;
import com.movilidad.transport.order.exception.InvalidStatusTransitionException;
import com.movilidad.transport.order.exception.OrderNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

/**
 * Operaciones de negocio sobre las ordenes de transporte.
 */
public interface OrderService {

    OrderResponse create(CreateOrderRequest request);

    /**
     * @throws OrderNotFoundException si el id no corresponde a ninguna orden
     */
    OrderResponse findById(UUID id);

    /**
     * @throws OrderNotFoundException          si el id no corresponde a ninguna orden
     * @throws InvalidStatusTransitionException si el estado actual no admite el estado solicitado
     */
    OrderResponse changeStatus(UUID id, UpdateOrderStatusRequest request);

    /**
     * Listado paginado. Los criterios nulos del filtro no restringen la busqueda.
     */
    Page<OrderResponse> search(OrderFilter filter, Pageable pageable);
}
