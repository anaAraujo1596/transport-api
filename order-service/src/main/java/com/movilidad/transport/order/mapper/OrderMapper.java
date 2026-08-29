package com.movilidad.transport.order.mapper;

import com.movilidad.transport.order.dto.CreateOrderRequest;
import com.movilidad.transport.order.dto.OrderResponse;
import com.movilidad.transport.order.entity.Order;
import org.mapstruct.Mapper;

import java.util.List;

/**
 * Conversion entre la entidad Order y sus DTOs.
 * <p>
 * Para el alta, MapStruct usa el unico constructor publico de {@link Order}, de modo que el
 * id, el estado inicial y las marcas de auditoria siguen siendo responsabilidad del dominio
 * y de JPA, no del mapper.
 */
@Mapper(config = CentralMapperConfig.class)
public interface OrderMapper {

    Order toEntity(CreateOrderRequest request);

    OrderResponse toResponse(Order order);

    List<OrderResponse> toResponseList(List<Order> orders);
}
