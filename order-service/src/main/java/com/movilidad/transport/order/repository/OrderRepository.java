package com.movilidad.transport.order.repository;

import com.movilidad.transport.order.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.UUID;

/**
 * Acceso a las ordenes. Los filtros del listado se resuelven con Specifications, por eso
 * el repositorio no declara metodos derivados por cada combinacion posible.
 */
@Repository
public interface OrderRepository extends JpaRepository<Order, UUID>, JpaSpecificationExecutor<Order> {
}
