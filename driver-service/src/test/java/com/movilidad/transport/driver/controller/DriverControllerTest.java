package com.movilidad.transport.driver.controller;

import com.movilidad.transport.driver.dto.CreateDriverRequest;
import com.movilidad.transport.driver.dto.DriverResponse;
import com.movilidad.transport.driver.exception.DriverNotFoundException;
import com.movilidad.transport.driver.exception.DuplicateLicenseNumberException;
import com.movilidad.transport.driver.service.DriverService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * La seguridad se desactiva para aislar el contrato HTTP del controlador.
 */
@WebMvcTest(DriverController.class)
@AutoConfigureMockMvc(addFilters = false)
class DriverControllerTest {

    private static final UUID DRIVER_ID = UUID.fromString("9b7c1e44-2f30-4a86-9c0d-5b2e8f7a3d10");
    private static final String LICENCIA = "CDMX-A1234567";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DriverService driverService;

    @Test
    @DisplayName("POST devuelve 201 con la cabecera Location del conductor creado")
    void createsDriver() throws Exception {
        when(driverService.create(any(CreateDriverRequest.class))).thenReturn(response(true));

        mockMvc.perform(post("/api/drivers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Maria Fernanda Lopez","licenseNumber":"CDMX-A1234567"}"""))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/drivers/" + DRIVER_ID))
                .andExpect(jsonPath("$.id").value(DRIVER_ID.toString()))
                .andExpect(jsonPath("$.licenseNumber").value(LICENCIA))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    @DisplayName("La licencia llega al servicio normalizada en mayusculas")
    void normalizesLicenseNumberBeforeReachingTheService() throws Exception {
        when(driverService.create(any(CreateDriverRequest.class))).thenReturn(response(true));

        mockMvc.perform(post("/api/drivers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"  Maria Fernanda Lopez  ","licenseNumber":" cdmx-a1234567 "}"""))
                .andExpect(status().isCreated());

        ArgumentCaptor<CreateDriverRequest> captor = ArgumentCaptor.forClass(CreateDriverRequest.class);
        verify(driverService).create(captor.capture());
        assertThat(captor.getValue().licenseNumber()).isEqualTo(LICENCIA);
        assertThat(captor.getValue().name()).isEqualTo("Maria Fernanda Lopez");
    }

    @Test
    @DisplayName("POST sin nombre devuelve 400 y no llama al servicio")
    void rejectsInvalidPayload() throws Exception {
        mockMvc.perform(post("/api/drivers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"","licenseNumber":"CDMX-A1234567"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.violations[?(@.field == 'name')]", hasSize(2)));

        verify(driverService, never()).create(any());
    }

    @Test
    @DisplayName("Una licencia con caracteres no permitidos devuelve 400")
    void rejectsLicenseWithInvalidCharacters() throws Exception {
        mockMvc.perform(post("/api/drivers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Maria Fernanda Lopez","licenseNumber":"CDMX A123/456"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.violations[?(@.field == 'licenseNumber')]", hasSize(1)));
    }

    @Test
    @DisplayName("Una licencia repetida devuelve 409")
    void returns409OnDuplicateLicense() throws Exception {
        when(driverService.create(any(CreateDriverRequest.class)))
                .thenThrow(new DuplicateLicenseNumberException(LICENCIA));

        mockMvc.perform(post("/api/drivers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Maria Fernanda Lopez","licenseNumber":"CDMX-A1234567"}"""))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_LICENSE_NUMBER"))
                .andExpect(jsonPath("$.path").value("/api/drivers"));
    }

    @Test
    void returnsActiveDrivers() throws Exception {
        when(driverService.findActive()).thenReturn(List.of(response(true)));

        mockMvc.perform(get("/api/drivers/active"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(DRIVER_ID.toString()))
                .andExpect(jsonPath("$[0].active").value(true));
    }

    @Test
    @DisplayName("Sin conductores activos se devuelve un arreglo vacio, no un 404")
    void returnsEmptyArrayWhenNoActiveDrivers() throws Exception {
        when(driverService.findActive()).thenReturn(List.of());

        mockMvc.perform(get("/api/drivers/active"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void returnsDriverById() throws Exception {
        when(driverService.findById(DRIVER_ID)).thenReturn(response(true));

        mockMvc.perform(get("/api/drivers/{id}", DRIVER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Maria Fernanda Lopez"));
    }

    @Test
    void returns404WhenDriverDoesNotExist() throws Exception {
        when(driverService.findById(DRIVER_ID)).thenThrow(new DriverNotFoundException(DRIVER_ID));

        mockMvc.perform(get("/api/drivers/{id}", DRIVER_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DRIVER_NOT_FOUND"));
    }

    @Test
    void returns400WhenIdIsNotAUuid() throws Exception {
        mockMvc.perform(get("/api/drivers/{id}", "no-es-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_UUID"));
    }

    private static DriverResponse response(boolean active) {
        return new DriverResponse(DRIVER_ID, "Maria Fernanda Lopez", LICENCIA, active);
    }
}
