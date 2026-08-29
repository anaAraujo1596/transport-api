package com.movilidad.transport.order.controller;

import com.movilidad.transport.order.dto.CreateOrderRequest;
import com.movilidad.transport.order.dto.OrderFilter;
import com.movilidad.transport.order.dto.OrderResponse;
import com.movilidad.transport.order.dto.UpdateOrderStatusRequest;
import com.movilidad.transport.order.entity.OrderStatus;
import com.movilidad.transport.order.exception.InvalidStatusTransitionException;
import com.movilidad.transport.order.exception.OrderNotFoundException;
import com.movilidad.transport.order.service.OrderService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * La seguridad se desactiva para aislar el contrato HTTP del controlador; la cadena de filtros
 * se cubre en las pruebas de seguridad.
 */
@WebMvcTest(OrderController.class)
@AutoConfigureMockMvc(addFilters = false)
class OrderControllerTest {

    private static final UUID ORDER_ID = UUID.fromString("3f2a6c58-9c1f-4d3e-8b77-0f5b4a1c9d21");
    private static final Instant CREADA = Instant.parse("2026-08-27T15:32:10Z");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderService orderService;

    @Test
    @DisplayName("POST devuelve 201 con la cabecera Location de la orden creada")
    void createsOrder() throws Exception {
        when(orderService.create(any(CreateOrderRequest.class))).thenReturn(response(OrderStatus.CREATED));

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"origin":"Toluca, Edo. Mex.","destination":"Queretaro, Qro."}"""))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/orders/" + ORDER_ID))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(ORDER_ID.toString()))
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andExpect(jsonPath("$.origin").value("Toluca, Edo. Mex."))
                .andExpect(jsonPath("$.createdAt").value(startsWith("2026-08-27T15:32:10")));

        ArgumentCaptor<CreateOrderRequest> captor = ArgumentCaptor.forClass(CreateOrderRequest.class);
        verify(orderService).create(captor.capture());
        assertThat(captor.getValue().destination()).isEqualTo("Queretaro, Qro.");
    }

    @Test
    @DisplayName("POST con origen vacio devuelve 400 y no llama al servicio")
    void rejectsInvalidPayload() throws Exception {
        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"origin":"","destination":"Queretaro, Qro."}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.path").value("/api/orders"));

        verify(orderService, never()).create(any());
    }

    @Test
    void returnsOrderById() throws Exception {
        when(orderService.findById(ORDER_ID)).thenReturn(response(OrderStatus.IN_TRANSIT));

        mockMvc.perform(get("/api/orders/{id}", ORDER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ORDER_ID.toString()))
                .andExpect(jsonPath("$.status").value("IN_TRANSIT"));
    }

    @Test
    void returns404WhenOrderDoesNotExist() throws Exception {
        when(orderService.findById(ORDER_ID)).thenThrow(new OrderNotFoundException(ORDER_ID));

        mockMvc.perform(get("/api/orders/{id}", ORDER_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"));
    }

    @Test
    void returns400WhenIdIsNotAUuid() throws Exception {
        mockMvc.perform(get("/api/orders/{id}", "no-es-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_UUID"));
    }

    @Test
    @DisplayName("GET sin parametros pagina por defecto de 20 ordenadas por fecha descendente")
    void appliesPaginationDefaults() throws Exception {
        when(orderService.search(any(OrderFilter.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(response(OrderStatus.CREATED)), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(ORDER_ID.toString()))
                .andExpect(jsonPath("$.page.size").value(20))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.totalElements").value(1));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(orderService).search(any(OrderFilter.class), captor.capture());

        Pageable pageable = captor.getValue();
        assertThat(pageable.getPageSize()).isEqualTo(20);
        assertThat(pageable.getSort().getOrderFor("createdAt"))
                .isNotNull()
                .extracting(Sort.Order::getDirection)
                .isEqualTo(Sort.Direction.DESC);
    }

    @Test
    @DisplayName("Los parametros de consulta se enlazan al filtro")
    void bindsQueryParametersToFilter() throws Exception {
        when(orderService.search(any(OrderFilter.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        mockMvc.perform(get("/api/orders")
                        .param("status", "IN_TRANSIT")
                        .param("createdFrom", "2026-08-01")
                        .param("createdTo", "2026-08-31")
                        .param("origin", "  toluca  ")
                        .param("destination", "queretaro"))
                .andExpect(status().isOk());

        ArgumentCaptor<OrderFilter> captor = ArgumentCaptor.forClass(OrderFilter.class);
        verify(orderService).search(captor.capture(), any(Pageable.class));

        OrderFilter filter = captor.getValue();
        assertThat(filter.status()).isEqualTo(OrderStatus.IN_TRANSIT);
        assertThat(filter.createdFrom()).isEqualTo(LocalDate.of(2026, 8, 1));
        assertThat(filter.createdTo()).isEqualTo(LocalDate.of(2026, 8, 31));
        assertThat(filter.origin()).isEqualTo("toluca");
        assertThat(filter.destination()).isEqualTo("queretaro");
    }

    @Test
    @DisplayName("Un rango de fechas invertido se rechaza con 400")
    void rejectsInvertedDateRange() throws Exception {
        mockMvc.perform(get("/api/orders")
                        .param("createdFrom", "2026-08-31")
                        .param("createdTo", "2026-08-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void changesStatus() throws Exception {
        when(orderService.changeStatus(eq(ORDER_ID), any(UpdateOrderStatusRequest.class)))
                .thenReturn(response(OrderStatus.IN_TRANSIT));

        mockMvc.perform(patch("/api/orders/{id}/status", ORDER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"IN_TRANSIT"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_TRANSIT"));
    }

    @Test
    @DisplayName("Una transicion no permitida devuelve 409")
    void returns409OnInvalidTransition() throws Exception {
        when(orderService.changeStatus(eq(ORDER_ID), any(UpdateOrderStatusRequest.class)))
                .thenThrow(new InvalidStatusTransitionException(OrderStatus.DELIVERED, OrderStatus.IN_TRANSIT));

        mockMvc.perform(patch("/api/orders/{id}/status", ORDER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"IN_TRANSIT"}"""))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"))
                .andExpect(jsonPath("$.path").value("/api/orders/" + ORDER_ID + "/status"));
    }

    @Test
    void returns400WhenStatusIsMissing() throws Exception {
        mockMvc.perform(patch("/api/orders/{id}/status", ORDER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void returns400WhenStatusDoesNotExist() throws Exception {
        mockMvc.perform(patch("/api/orders/{id}/status", ORDER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"ENTREGADO"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ENUM_VALUE"))
                .andExpect(jsonPath("$.message").value(containsString("DELIVERED")));
    }

    private static OrderResponse response(OrderStatus status) {
        return new OrderResponse(ORDER_ID, status, "Toluca, Edo. Mex.", "Queretaro, Qro.", CREADA, CREADA);
    }
}
