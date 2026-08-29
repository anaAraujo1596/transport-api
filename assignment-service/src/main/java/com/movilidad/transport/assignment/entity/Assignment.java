package com.movilidad.transport.assignment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.proxy.HibernateProxy;
import org.hibernate.type.SqlTypes;

import java.util.UUID;

/**
 * Asignacion de un conductor a una orden.
 * <p>
 * La orden y el conductor viven en otros servicios, asi que aqui solo se guardan sus
 * identificadores: no hay claves foraneas entre bases distintas. La restriccion unica sobre
 * order_id es la que garantiza que una orden no termine con dos conductores.
 */
@Entity
@Getter
@Table(name = "assignments",
        uniqueConstraints = @UniqueConstraint(name = "uk_assignments_order_id", columnNames = "order_id"),
        indexes = @Index(name = "idx_assignments_driver_id", columnList = "driver_id"))
public class Assignment extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "id", columnDefinition = "char(36)", nullable = false, updatable = false)
    private UUID id;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "order_id", columnDefinition = "char(36)", nullable = false, updatable = false)
    private UUID orderId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "driver_id", columnDefinition = "char(36)", nullable = false)
    private UUID driverId;

    protected Assignment() {
        // requerido por JPA
    }

    public Assignment(UUID orderId, UUID driverId) {
        this.orderId = orderId;
        this.driverId = driverId;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Assignment that)) {
            return false;
        }
        // Dos referencias solo son la misma asignacion si ya tienen identificador asignado.
        return id != null && id.equals(unwrapId(that));
    }

    @Override
    public int hashCode() {
        // Constante a proposito: el id se asigna al persistir y el hash no puede cambiar
        // mientras la instancia este dentro de una coleccion.
        return Assignment.class.hashCode();
    }

    @Override
    public String toString() {
        return "Assignment{id=%s, orderId=%s, driverId=%s}".formatted(id, orderId, driverId);
    }

    private static UUID unwrapId(Assignment assignment) {
        return assignment instanceof HibernateProxy proxy
                ? (UUID) proxy.getHibernateLazyInitializer().getIdentifier()
                : assignment.id;
    }
}
