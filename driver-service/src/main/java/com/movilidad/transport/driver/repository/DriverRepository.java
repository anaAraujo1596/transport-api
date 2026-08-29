package com.movilidad.transport.driver.repository;

import com.movilidad.transport.driver.entity.Driver;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface DriverRepository extends JpaRepository<Driver, UUID> {

    /**
     * Conductores disponibles para recibir asignaciones, en orden alfabetico.
     */
    List<Driver> findByActiveTrueOrderByNameAsc();

    boolean existsByLicenseNumber(String licenseNumber);
}
