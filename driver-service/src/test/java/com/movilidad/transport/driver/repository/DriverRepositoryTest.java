package com.movilidad.transport.driver.repository;

import com.movilidad.transport.driver.entity.Driver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifica las consultas derivadas y la restriccion unica contra la base en memoria del
 * perfil de pruebas.
 */
@DataJpaTest
@ActiveProfiles("test")
class DriverRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private DriverRepository driverRepository;

    @BeforeEach
    void cargarConductores() {
        entityManager.persist(new Driver("Maria Lopez", "CDMX-A1234567"));
        entityManager.persist(new Driver("Ana Ruiz", "CDMX-B7654321"));
        entityManager.persist(inactive(new Driver("Jorge Mena", "CDMX-C1112223")));
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    @DisplayName("El listado trae solo los activos y en orden alfabetico")
    void returnsOnlyActiveDriversSortedByName() {
        List<Driver> activos = driverRepository.findByActiveTrueOrderByNameAsc();

        assertThat(activos)
                .extracting(Driver::getName)
                .containsExactly("Ana Ruiz", "Maria Lopez");
    }

    @Test
    void detectsExistingLicenseNumber() {
        assertThat(driverRepository.existsByLicenseNumber("CDMX-A1234567")).isTrue();
        assertThat(driverRepository.existsByLicenseNumber("CDMX-Z0000000")).isFalse();
    }

    @Test
    @DisplayName("La base rechaza dos conductores con la misma licencia")
    void enforcesUniqueLicenseNumber() {
        // Se guarda por el repositorio para que la excepcion llegue ya traducida por Spring.
        assertThatThrownBy(() -> driverRepository.saveAndFlush(new Driver("Homonimo", "CDMX-A1234567")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void assignsIdAndAuditTimestampsOnPersist() {
        Driver guardado = driverRepository.save(new Driver("Luis Prado", "CDMX-D4445556"));
        entityManager.flush();

        assertThat(guardado.getId()).isNotNull();
        assertThat(guardado.getCreatedAt()).isNotNull();
        assertThat(guardado.getUpdatedAt()).isNotNull();
        assertThat(guardado.isActive()).isTrue();
    }

    private static Driver inactive(Driver driver) {
        ReflectionTestUtils.setField(driver, "active", false);
        return driver;
    }
}
