package com.movilidad.transport.order.entity;

import com.movilidad.transport.order.exception.InvalidStatusTransitionException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.proxy.HibernateProxy;
import org.hibernate.type.SqlTypes;

import java.util.UUID;

/**
 * Orden de transporte. La tabla se llama "orders" porque ORDER es palabra reservada en MySQL.
 * <p>
 * El identificador lo genera Hibernate como UUID y se persiste como char(36) para que sea
 * legible al consultar la base directamente.
 */
@Entity
@Getter
@Table(name = "orders", indexes = {
        @Index(name = "idx_orders_status", columnList = "status"),
        @Index(name = "idx_orders_created_at", columnList = "created_at"),
        @Index(name = "idx_orders_origin", columnList = "origin"),
        @Index(name = "idx_orders_destination", columnList = "destination")
})
public class Order extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "id", columnDefinition = "char(36)", nullable = false, updatable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private OrderStatus status;

    @Column(name = "origin", nullable = false, length = 150)
    private String origin;

    @Column(name = "destination", nullable = false, length = 150)
    private String destination;

    protected Order() {
        // requerido por JPA
    }

    /**
     * Toda orden nace en estado CREATED; el estado no se recibe desde el exterior.
     */
    public Order(String origin, String destination) {
        this.origin = origin;
        this.destination = destination;
        this.status = OrderStatus.CREATED;
    }

    /**
     * Aplica el cambio de estado respetando el flujo definido en {@link OrderStatus}.
     *
     * @throws InvalidStatusTransitionException si la transicion no esta permitida
     */
    public void changeStatusTo(OrderStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new InvalidStatusTransitionException(status, target);
        }
        this.status = target;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Order that)) {
            return false;
        }
        // Dos referencias solo son la misma orden si ya tienen identificador asignado.
        return id != null && id.equals(unwrapId(that));
    }

    @Override
    public int hashCode() {
        // Constante a proposito: el id se asigna al persistir y el hash no puede cambiar
        // mientras la instancia este dentro de una coleccion.
        return Order.class.hashCode();
    }

    @Override
    public String toString() {
        return "Order{id=%s, status=%s, origin='%s', destination='%s'}"
                .formatted(id, status, origin, destination);
    }

    private static UUID unwrapId(Order order) {
        return order instanceof HibernateProxy proxy
                ? (UUID) proxy.getHibernateLazyInitializer().getIdentifier()
                : order.id;
    }
}
