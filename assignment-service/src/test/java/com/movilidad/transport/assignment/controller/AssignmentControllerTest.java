package com.movilidad.transport.assignment.controller;

import com.movilidad.transport.assignment.client.dto.OrderStatus;
import com.movilidad.transport.assignment.dto.AssignmentResponse;
import com.movilidad.transport.assignment.dto.CreateAssignmentRequest;
import com.movilidad.transport.assignment.exception.DriverNotActiveException;
import com.movilidad.transport.assignment.exception.ExternalServiceException;
import com.movilidad.transport.assignment.exception.ExternalServiceUnavailableException;
import com.movilidad.transport.assignment.exception.OrderNotAssignableException;
import com.movilidad.transport.assignment.exception.OrderNotFoundException;
import com.movilidad.transport.assignment.service.AssignmentService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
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
@WebMvcTest(AssignmentController.class)
@AutoConfigureMockMvc(addFilters = false)
class AssignmentControllerTest {

    private static final UUID ASSIGNMENT_ID = UUID.fromString("c41d8a90-6b2e-4f15-8a77-1d0e9c4b7f32");
    private static final UUID ORDER_ID = UUID.fromString("3f2a6c58-9c1f-4d3e-8b77-0f5b4a1c9d21");
    private static final UUID DRIVER_ID = UUID.fromString("9b7c1e44-2f30-4a86-9c0d-5b2e8f7a3d10");

    private static final String CUERPO = """
            {"orderId":"3f2a6c58-9c1f-4d3e-8b77-0f5b4a1c9d21","driverId":"9b7c1e44-2f30-4a86-9c0d-5b2e8f7a3d10"}""";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AssignmentService assignmentService;

    @Test
    @DisplayName("POST devuelve 201 con la cabecera Location de la asignacion creada")
    void createsAssignment() throws Exception {
        when(assignmentService.create(any(CreateAssignmentRequest.class))).thenReturn(response());

        mockMvc.perform(post("/api/assignments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/assignments/" + ASSIGNMENT_ID))
                .andExpect(jsonPath("$.id").value(ASSIGNMENT_ID.toString()))
                .andExpect(jsonPath("$.orderId").value(ORDER_ID.toString()))
                .andExpect(jsonPath("$.driverId").value(DRIVER_ID.toString()));
    }

    @Test
    @DisplayName("Sin driverId devuelve 400 y no llama al servicio")
    void rejectsMissingDriverId() throws Exception {
        mockMvc.perform(post("/api/assignments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":"3f2a6c58-9c1f-4d3e-8b77-0f5b4a1c9d21"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.violations[0].field").value("driverId"));

        verify(assignmentService, never()).create(any());
    }

    @Test
    void rejectsMalformedUuidInBody() throws Exception {
        mockMvc.perform(post("/api/assignments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":"no-es-uuid","driverId":"9b7c1e44-2f30-4a86-9c0d-5b2e8f7a3d10"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_UUID"))
                .andExpect(jsonPath("$.message").value(containsString("orderId")));
    }

    @Test
    @DisplayName("Una orden inexistente en order-service se refleja como 404")
    void returns404WhenOrderDoesNotExist() throws Exception {
        when(assignmentService.create(any(CreateAssignmentRequest.class)))
                .thenThrow(new OrderNotFoundException(ORDER_ID));

        mockMvc.perform(post("/api/assignments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"));
    }

    @Test
    void returns409WhenDriverIsInactive() throws Exception {
        when(assignmentService.create(any(CreateAssignmentRequest.class)))
                .thenThrow(new DriverNotActiveException(DRIVER_ID));

        mockMvc.perform(post("/api/assignments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DRIVER_NOT_ACTIVE"));
    }

    @Test
    void returns409WhenOrderIsNotInCreatedStatus() throws Exception {
        when(assignmentService.create(any(CreateAssignmentRequest.class)))
                .thenThrow(new OrderNotAssignableException(ORDER_ID, OrderStatus.IN_TRANSIT));

        mockMvc.perform(post("/api/assignments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_ASSIGNABLE"))
                .andExpect(jsonPath("$.message").value(containsString("IN_TRANSIT")));
    }

    @Test
    @DisplayName("Un error del servicio remoto se traduce a 502, no a un 4xx propio")
    void returns502WhenRemoteServiceFails() throws Exception {
        when(assignmentService.create(any(CreateAssignmentRequest.class)))
                .thenThrow(new ExternalServiceException("order-service", 500, new RuntimeException()));

        mockMvc.perform(post("/api/assignments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("EXTERNAL_SERVICE_ERROR"));
    }

    @Test
    @DisplayName("Un servicio remoto caido se traduce a 503, que si invita a reintentar")
    void returns503WhenRemoteServiceIsUnavailable() throws Exception {
        when(assignmentService.create(any(CreateAssignmentRequest.class)))
                .thenThrow(new ExternalServiceUnavailableException("driver-service", new RuntimeException()));

        mockMvc.perform(post("/api/assignments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("EXTERNAL_SERVICE_UNAVAILABLE"));
    }

    @Test
    void returnsAssignmentById() throws Exception {
        when(assignmentService.findById(ASSIGNMENT_ID)).thenReturn(response());

        mockMvc.perform(get("/api/assignments/{id}", ASSIGNMENT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ASSIGNMENT_ID.toString()));
    }

    @Test
    void returns400WhenIdIsNotAUuid() throws Exception {
        mockMvc.perform(get("/api/assignments/{id}", "no-es-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_UUID"));
    }

    private static AssignmentResponse response() {
        return new AssignmentResponse(ASSIGNMENT_ID, ORDER_ID, DRIVER_ID,
                Instant.parse("2026-08-27T15:32:10Z"));
    }
}
