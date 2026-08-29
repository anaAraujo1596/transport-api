package com.movilidad.transport.driver.service;

import com.movilidad.transport.driver.dto.CreateDriverRequest;
import com.movilidad.transport.driver.dto.DriverResponse;
import com.movilidad.transport.driver.entity.Driver;
import com.movilidad.transport.driver.exception.ApiException;
import com.movilidad.transport.driver.exception.DriverNotFoundException;
import com.movilidad.transport.driver.exception.DuplicateLicenseNumberException;
import com.movilidad.transport.driver.mapper.DriverMapper;
import com.movilidad.transport.driver.mapper.DriverMapperImpl;
import com.movilidad.transport.driver.repository.DriverRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DriverServiceImplTest {

    private static final UUID DRIVER_ID = UUID.fromString("9b7c1e44-2f30-4a86-9c0d-5b2e8f7a3d10");
    private static final String LICENCIA = "CDMX-A1234567";

    @Mock
    private DriverRepository driverRepository;

    // El mapper es codigo generado sin dependencias: se usa el real para validar la conversion completa.
    private final DriverMapper driverMapper = new DriverMapperImpl();

    private DriverService driverService;

    @BeforeEach
    void setUp() {
        driverService = new DriverServiceImpl(driverRepository, driverMapper);
    }

    @Nested
    class Alta {

        @Test
        @DisplayName("El conductor se registra activo y se devuelve con su id")
        void createsActiveDriver() {
            when(driverRepository.existsByLicenseNumber(LICENCIA)).thenReturn(false);
            when(driverRepository.save(any(Driver.class))).thenAnswer(invocation ->
                    persisted(invocation.getArgument(0)));

            DriverResponse response = driverService.create(new CreateDriverRequest("Maria Lopez", LICENCIA));

            assertThat(response.id()).isEqualTo(DRIVER_ID);
            assertThat(response.name()).isEqualTo("Maria Lopez");
            assertThat(response.licenseNumber()).isEqualTo(LICENCIA);
            assertThat(response.active()).isTrue();

            ArgumentCaptor<Driver> captor = ArgumentCaptor.forClass(Driver.class);
            verify(driverRepository).save(captor.capture());
            assertThat(captor.getValue().isActive()).isTrue();
        }

        @Test
        @DisplayName("Una licencia ya registrada se rechaza sin intentar guardar")
        void rejectsDuplicateLicenseNumber() {
            when(driverRepository.existsByLicenseNumber(LICENCIA)).thenReturn(true);

            assertThatThrownBy(() -> driverService.create(new CreateDriverRequest("Maria Lopez", LICENCIA)))
                    .isInstanceOf(DuplicateLicenseNumberException.class)
                    .hasMessageContaining(LICENCIA);

            verify(driverRepository, never()).save(any(Driver.class));
        }

        @Test
        @DisplayName("La licencia se compara ya normalizada en mayusculas")
        void checksUniquenessWithNormalizedLicense() {
            when(driverRepository.existsByLicenseNumber(LICENCIA)).thenReturn(true);

            assertThatThrownBy(() -> driverService.create(new CreateDriverRequest("Maria Lopez", " cdmx-a1234567 ")))
                    .isInstanceOf(DuplicateLicenseNumberException.class);

            verify(driverRepository).existsByLicenseNumber(LICENCIA);
        }
    }

    @Nested
    class Consulta {

        @Test
        void returnsDriverById() {
            when(driverRepository.findById(DRIVER_ID)).thenReturn(Optional.of(persisted(newDriver())));

            assertThat(driverService.findById(DRIVER_ID).licenseNumber()).isEqualTo(LICENCIA);
        }

        @Test
        @DisplayName("Un id inexistente lanza DriverNotFoundException")
        void failsWhenDriverDoesNotExist() {
            when(driverRepository.findById(DRIVER_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> driverService.findById(DRIVER_ID))
                    .isInstanceOf(DriverNotFoundException.class)
                    .hasMessageContaining(DRIVER_ID.toString());
        }
    }

    @Nested
    class ListadoDeActivos {

        @Test
        @DisplayName("Se devuelven los conductores activos en el orden que da el repositorio")
        void returnsActiveDrivers() {
            when(driverRepository.findByActiveTrueOrderByNameAsc()).thenReturn(List.of(
                    persisted(new Driver("Ana Ruiz", "CDMX-B7654321")),
                    persisted(new Driver("Maria Lopez", LICENCIA))));

            List<DriverResponse> activos = driverService.findActive();

            assertThat(activos).hasSize(2)
                    .extracting(DriverResponse::name)
                    .containsExactly("Ana Ruiz", "Maria Lopez");
            assertThat(activos).allMatch(DriverResponse::active);
        }

        @Test
        @DisplayName("Sin conductores activos la lista viene vacia, no nula")
        void returnsEmptyListWhenNoneActive() {
            when(driverRepository.findByActiveTrueOrderByNameAsc()).thenReturn(List.of());

            assertThat(driverService.findActive()).isEmpty();
        }
    }

    /**
     * El servicio no captura los fallos de persistencia: los deja subir para que sea el
     * manejador global quien decida el codigo HTTP.
     */
    @Nested
    class FallosDeInfraestructura {

        @Test
        @DisplayName("La carrera contra la restriccion unica se propaga sin envolver")
        void propagatesIntegrityViolationOnCreate() {
            when(driverRepository.existsByLicenseNumber(LICENCIA)).thenReturn(false);
            when(driverRepository.save(any(Driver.class)))
                    .thenThrow(new DataIntegrityViolationException("uk_drivers_license_number"));

            assertThatThrownBy(() -> driverService.create(new CreateDriverRequest("Maria Lopez", LICENCIA)))
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .isNotInstanceOf(ApiException.class);
        }

        @Test
        @DisplayName("Si la base no responde, la consulta no se convierte en un 404")
        void doesNotDisguiseDatabaseFailureAsNotFound() {
            when(driverRepository.findById(DRIVER_ID))
                    .thenThrow(new DataAccessResourceFailureException("conexion perdida"));

            assertThatThrownBy(() -> driverService.findById(DRIVER_ID))
                    .isInstanceOf(DataAccessResourceFailureException.class)
                    .isNotInstanceOf(DriverNotFoundException.class);
        }

        @Test
        void propagatesFailureOnActiveListing() {
            when(driverRepository.findByActiveTrueOrderByNameAsc())
                    .thenThrow(new DataAccessResourceFailureException("conexion perdida"));

            assertThatThrownBy(() -> driverService.findActive())
                    .isInstanceOf(DataAccessResourceFailureException.class);
        }
    }

    private static Driver newDriver() {
        return new Driver("Maria Lopez", LICENCIA);
    }

    /**
     * Simula el estado en que queda un conductor despues de persistirlo: id y auditoria asignados
     * por Hibernate, que en un test unitario no interviene.
     */
    private static Driver persisted(Driver driver) {
        Instant ahora = Instant.parse("2026-08-27T15:32:10Z");
        ReflectionTestUtils.setField(driver, "id", DRIVER_ID);
        ReflectionTestUtils.setField(driver, "createdAt", ahora);
        ReflectionTestUtils.setField(driver, "updatedAt", ahora);
        return driver;
    }
}
