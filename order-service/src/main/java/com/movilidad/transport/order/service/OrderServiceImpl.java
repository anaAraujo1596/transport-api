package com.movilidad.transport.order.service;

import com.movilidad.transport.order.dto.CreateOrderRequest;
import com.movilidad.transport.order.dto.OrderFilter;
import com.movilidad.transport.order.dto.OrderResponse;
import com.movilidad.transport.order.dto.UpdateOrderStatusRequest;
import com.movilidad.transport.order.entity.Order;
import com.movilidad.transport.order.entity.OrderStatus;
import com.movilidad.transport.order.exception.OrderNotFoundException;
import com.movilidad.transport.order.mapper.OrderMapper;
import com.movilidad.transport.order.repository.OrderRepository;
import com.movilidad.transport.order.repository.OrderSpecifications;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class OrderServiceImpl implements OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderServiceImpl.class);

    private final OrderRepository orderRepository;
    private final OrderMapper orderMapper;

    public OrderServiceImpl(OrderRepository orderRepository, OrderMapper orderMapper) {
        this.orderRepository = orderRepository;
        this.orderMapper = orderMapper;
    }

    @Override
    @Transactional
    public OrderResponse create(CreateOrderRequest request) {
        Order order = orderRepository.save(orderMapper.toEntity(request));

        log.info("Orden creada id={} origen='{}' destino='{}'",
                order.getId(), order.getOrigin(), order.getDestination());

        return orderMapper.toResponse(order);
    }

    @Override
    public OrderResponse findById(UUID id) {
        return orderMapper.toResponse(getOrFail(id));
    }

    @Override
    @Transactional
    public OrderResponse changeStatus(UUID id, UpdateOrderStatusRequest request) {
        Order order = getOrFail(id);
        OrderStatus anterior = order.getStatus();

        // La regla de transicion vive en la entidad; si no aplica, lanza
        // InvalidStatusTransitionException y la transaccion no toca la base.
        order.changeStatusTo(request.status());

        log.info("Orden id={} cambio de estado {} -> {}", id, anterior, order.getStatus());

        // No hace falta save(): la orden esta gestionada y el cambio se sincroniza al hacer commit.
        return orderMapper.toResponse(order);
    }

    @Override
    public Page<OrderResponse> search(OrderFilter filter, Pageable pageable) {
        Specification<Order> specification = OrderSpecifications.from(filter);
        Page<OrderResponse> page = orderRepository.findAll(specification, pageable)
                .map(orderMapper::toResponse);

        log.debug("Busqueda de ordenes filtro={} pagina={} resultados={} totales={}",
                filter, pageable.getPageNumber(), page.getNumberOfElements(), page.getTotalElements());

        return page;
    }

    private Order getOrFail(UUID id) {
        return orderRepository.findById(id).orElseThrow(() -> new OrderNotFoundException(id));
    }
}
