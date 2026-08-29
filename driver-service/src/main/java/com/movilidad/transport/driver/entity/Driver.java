package com.movilidad.transport.driver.entity;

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
 * Conductor de la flota.
 * <p>
 * El numero de licencia es la clave natural del conductor: se guarda normalizado en mayusculas
 * y con restriccion unica, para que la comparacion no dependa de como lo teclee el usuario.
 */
@Entity
@Getter
@Table(name = "drivers",
        uniqueConstraints = @UniqueConstraint(name = "uk_drivers_license_number", columnNames = "license_number"),
        indexes = @Index(name = "idx_drivers_active", columnList = "active"))
public class Driver extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "id", columnDefinition = "char(36)", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "license_number", nullable = false, length = 30)
    private String licenseNumber;

    @Column(name = "active", nullable = false)
    private boolean active;

    protected Driver() {
        // requerido por JPA
    }

    /**
     * Todo conductor se da de alta activo; la baja es una operacion posterior.
     */
    public Driver(String name, String licenseNumber) {
        this.name = name;
        this.licenseNumber = licenseNumber;
        this.active = true;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Driver that)) {
            return false;
        }
        // Dos referencias solo son el mismo conductor si ya tienen identificador asignado.
        return id != null && id.equals(unwrapId(that));
    }

    @Override
    public int hashCode() {
        // Constante a proposito: el id se asigna al persistir y el hash no puede cambiar
        // mientras la instancia este dentro de una coleccion.
        return Driver.class.hashCode();
    }

    @Override
    public String toString() {
        return "Driver{id=%s, name='%s', licenseNumber='%s', active=%s}"
                .formatted(id, name, licenseNumber, active);
    }

    private static UUID unwrapId(Driver driver) {
        return driver instanceof HibernateProxy proxy
                ? (UUID) proxy.getHibernateLazyInitializer().getIdentifier()
                : driver.id;
    }
}
