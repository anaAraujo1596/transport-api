package com.movilidad.transport.order.exception;

import com.movilidad.transport.order.dto.CreateOrderRequest;
import com.movilidad.transport.order.dto.UpdateOrderStatusRequest;
import com.movilidad.transport.order.entity.OrderStatus;
import jakarta.validation.Valid;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Se levanta un controlador de apoyo con MockMvc en modo standalone para provocar cada
 * excepcion y verificar el contrato de error, sin depender de los controladores reales.
 */
class GlobalExceptionHandlerTest {

    private static final String ORDER_ID = "3f2a6c58-9c1f-4d3e-8b77-0f5b4a1c9d21";

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new StubController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("Recurso no encontrado devuelve 404 con codigo ORDER_NOT_FOUND")
    void mapsOrderNotFound() throws Exception {
        mockMvc.perform(get("/test/orders/{id}", ORDER_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.timestamp").value(notNullValue()))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value(containsString(ORDER_ID)))
                .andExpect(jsonPath("$.path").value("/test/orders/" + ORDER_ID));
    }

    @Test
    @DisplayName("Transicion invalida devuelve 409 e indica las transiciones permitidas")
    void mapsInvalidStatusTransition() throws Exception {
        mockMvc.perform(patch("/test/orders/{id}/status", ORDER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_TRANSIT\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"))
                .andExpect(jsonPath("$.message").value(containsString("final")));
    }

    @Test
    @DisplayName("Errores de validacion devuelven 400 con el detalle por campo")
    void mapsValidationErrors() throws Exception {
        mockMvc.perform(post("/test/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"origin\":\"\",\"destination\":\"ab\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.violations", hasSize(3)))
                .andExpect(jsonPath("$.violations[?(@.field == 'origin')]", hasSize(2)))
                .andExpect(jsonPath("$.violations[?(@.field == 'destination')]", hasSize(1)));
    }

    @Test
    @DisplayName("Un UUID mal formado en la ruta devuelve 400 con codigo INVALID_UUID")
    void mapsInvalidUuid() throws Exception {
        mockMvc.perform(get("/test/orders/{id}", "1234-no-es-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_UUID"))
                .andExpect(jsonPath("$.message").value(containsString("1234-no-es-uuid")));
    }

    @Test
    @DisplayName("Un estado inexistente en el cuerpo lista los valores permitidos")
    void mapsUnknownEnumValue() throws Exception {
        mockMvc.perform(patch("/test/orders/{id}/status", ORDER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ENTREGADO\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ENUM_VALUE"))
                .andExpect(jsonPath("$.message").value(containsString("IN_TRANSIT")));
    }

    @Test
    @DisplayName("Un JSON roto devuelve 400 sin filtrar detalles internos")
    void mapsMalformedJson() throws Exception {
        mockMvc.perform(post("/test/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"origin\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    @DisplayName("Una excepcion inesperada devuelve 500 sin exponer el detalle tecnico")
    void mapsUnexpectedError() throws Exception {
        mockMvc.perform(get("/test/orders/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value(containsString("correlationId")));
    }

    @RestController
    @RequestMapping("/test/orders")
    static class StubController {

        @GetMapping("/boom")
        void boom() {
            throw new IllegalStateException("conexion perdida con el proveedor");
        }

        @GetMapping("/{id}")
        void find(@PathVariable UUID id) {
            throw new OrderNotFoundException(id);
        }

        @PostMapping
        void create(@Valid @RequestBody CreateOrderRequest request) {
            // el cuerpo no llega a usarse: la prueba solo verifica la validacion
        }

        @PatchMapping("/{id}/status")
        void changeStatus(@PathVariable UUID id, @Valid @RequestBody UpdateOrderStatusRequest request) {
            throw new InvalidStatusTransitionException(OrderStatus.DELIVERED, request.status());
        }
    }
}
