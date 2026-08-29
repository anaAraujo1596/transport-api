package com.movilidad.transport.assignment.service;

import com.movilidad.transport.assignment.client.DriverClient;
import com.movilidad.transport.assignment.client.OrderClient;
import com.movilidad.transport.assignment.client.dto.DriverSummary;
import com.movilidad.transport.assignment.client.dto.OrderStatus;
import com.movilidad.transport.assignment.client.dto.OrderSummary;
import com.movilidad.transport.assignment.dto.AssignmentResponse;
import com.movilidad.transport.assignment.dto.CreateAssignmentRequest;
import com.movilidad.transport.assignment.entity.Assignment;
import com.movilidad.transport.assignment.exception.AssignmentNotFoundException;
import com.movilidad.transport.assignment.exception.DriverNotActiveException;
import com.movilidad.transport.assignment.exception.DriverNotFoundException;
import com.movilidad.transport.assignment.exception.ExternalServiceUnavailableException;
import com.movilidad.transport.assignment.exception.OrderAlreadyAssignedException;
import com.movilidad.transport.assignment.exception.OrderNotAssignableException;
import com.movilidad.transport.assignment.exception.OrderNotFoundException;
import com.movilidad.transport.assignment.mapper.AssignmentMapper;
import com.movilidad.transport.assignment.mapper.AssignmentMapperImpl;
import com.movilidad.transport.assignment.repository.AssignmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AssignmentServiceImplTest {

    private static final UUID ASSIGNMENT_ID = UUID.fromString("c41d8a90-6b2e-4f15-8a77-1d0e9c4b7f32");
    private static final UUID ORDER_ID = UUID.fromString("3f2a6c58-9c1f-4d3e-8b77-0f5b4a1c9d21");
    private static final UUID DRIVER_ID = UUID.fromString("9b7c1e44-2f30-4a86-9c0d-5b2e8f7a3d10");

    @Mock
    private AssignmentRepository assignmentRepository;

    @Mock
    private OrderClient orderClient;

    @Mock
    private DriverClient driverClient;

    // El mapper es codigo generado sin dependencias: se usa el real para validar la conversion.
    private final AssignmentMapper assignmentMapper = new AssignmentMapperImpl();

    private AssignmentService assignmentService;

    @BeforeEach
    void setUp() {
        assignmentService = new AssignmentServiceImpl(
                assignmentRepository, assignmentMapper, orderClient, driverClient);
    }

    @Nested
    class AsignacionExitosa {

        @Test
        @DisplayName("Con orden en CREATED y conductor activo se registra la asignacion")
        void createsAssignment() {
            when(assignmentRepository.existsByOrderId(ORDER_ID)).thenReturn(false);
            when(orderClient.findById(ORDER_ID)).thenReturn(Optional.of(order(OrderStatus.CREATED)));
            when(driverClient.findById(DRIVER_ID)).thenReturn(Optional.of(driver(true)));
            when(assignmentRepository.save(any(Assignment.class))).thenAnswer(invocation ->
                    persisted(invocation.getArgument(0)));

            AssignmentResponse response = assignmentService.create(request());

            assertThat(response.id()).isEqualTo(ASSIGNMENT_ID);
            assertThat(response.orderId()).isEqualTo(ORDER_ID);
            assertThat(response.driverId()).isEqualTo(DRIVER_ID);
            assertThat(response.createdAt()).isNotNull();
        }
    }

    @Nested
    class ValidacionesDeNegocio {

        @Test
        @DisplayName("Una orden ya asignada se rechaza sin gastar llamadas remotas")
        void rejectsAlreadyAssignedOrderBeforeCallingRemotes() {
            when(assignmentRepository.existsByOrderId(ORDER_ID)).thenReturn(true);

            assertThatThrownBy(() -> assignmentService.create(request()))
                    .isInstanceOf(OrderAlreadyAssignedException.class);

            verifyNoInteractions(orderClient, driverClient);
            verify(assignmentRepository, never()).save(any());
        }

        @Test
        void rejectsUnknownOrder() {
            when(assignmentRepository.existsByOrderId(ORDER_ID)).thenReturn(false);
            when(orderClient.findById(ORDER_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> assignmentService.create(request()))
                    .isInstanceOf(OrderNotFoundException.class)
                    .hasMessageContaining(ORDER_ID.toString());

            verifyNoInteractions(driverClient);
        }

        @Test
        void rejectsUnknownDriver() {
            when(assignmentRepository.existsByOrderId(ORDER_ID)).thenReturn(false);
            when(orderClient.findById(ORDER_ID)).thenReturn(Optional.of(order(OrderStatus.CREATED)));
            when(driverClient.findById(DRIVER_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> assignmentService.create(request()))
                    .isInstanceOf(DriverNotFoundException.class)
                    .hasMessageContaining(DRIVER_ID.toString());

            verify(assignmentRepository, never()).save(any());
        }

        @Test
        @DisplayName("Un conductor dado de baja no puede recibir la orden")
        void rejectsInactiveDriver() {
            when(assignmentRepository.existsByOrderId(ORDER_ID)).thenReturn(false);
            when(orderClient.findById(ORDER_ID)).thenReturn(Optional.of(order(OrderStatus.CREATED)));
            when(driverClient.findById(DRIVER_ID)).thenReturn(Optional.of(driver(false)));

            assertThatThrownBy(() -> assignmentService.create(request()))
                    .isInstanceOf(DriverNotActiveException.class);

            verify(assignmentRepository, never()).save(any());
        }

        @ParameterizedTest(name = "una orden en {0} no admite asignacion")
        @EnumSource(value = OrderStatus.class, names = {"IN_TRANSIT", "DELIVERED", "CANCELLED"})
        void rejectsOrderOutsideCreatedStatus(OrderStatus status) {
            when(assignmentRepository.existsByOrderId(ORDER_ID)).thenReturn(false);
            when(orderClient.findById(ORDER_ID)).thenReturn(Optional.of(order(status)));
            when(driverClient.findById(DRIVER_ID)).thenReturn(Optional.of(driver(true)));

            assertThatThrownBy(() -> assignmentService.create(request()))
                    .isInstanceOf(OrderNotAssignableException.class)
                    .hasMessageContaining(status.name());

            verify(assignmentRepository, never()).save(any());
        }
    }

    @Nested
    class FallosDeIntegracion {

        @Test
        @DisplayName("Si order-service no responde, no se registra nada")
        void doesNotAssignWhenOrderServiceIsDown() {
            when(assignmentRepository.existsByOrderId(ORDER_ID)).thenReturn(false);
            when(orderClient.findById(ORDER_ID))
                    .thenThrow(new ExternalServiceUnavailableException("order-service", new RuntimeException()));

            assertThatThrownBy(() -> assignmentService.create(request()))
                    .isInstanceOf(ExternalServiceUnavailableException.class);

            verifyNoInteractions(driverClient);
            verify(assignmentRepository, never()).save(any());
        }

        @Test
        @DisplayName("Si driver-service no responde, no se registra nada")
        void doesNotAssignWhenDriverServiceIsDown() {
            when(assignmentRepository.existsByOrderId(ORDER_ID)).thenReturn(false);
            when(orderClient.findById(ORDER_ID)).thenReturn(Optional.of(order(OrderStatus.CREATED)));
            when(driverClient.findById(DRIVER_ID))
                    .thenThrow(new ExternalServiceUnavailableException("driver-service", new RuntimeException()));

            assertThatThrownBy(() -> assignmentService.create(request()))
                    .isInstanceOf(ExternalServiceUnavailableException.class);

            verify(assignmentRepository, never()).save(any());
        }
    }

    @Nested
    class Consulta {

        @Test
        void returnsAssignmentById() {
            when(assignmentRepository.findById(ASSIGNMENT_ID))
                    .thenReturn(Optional.of(persisted(new Assignment(ORDER_ID, DRIVER_ID))));

            assertThat(assignmentService.findById(ASSIGNMENT_ID).orderId()).isEqualTo(ORDER_ID);
        }

        @Test
        void failsWhenAssignmentDoesNotExist() {
            when(assignmentRepository.findById(ASSIGNMENT_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> assignmentService.findById(ASSIGNMENT_ID))
                    .isInstanceOf(AssignmentNotFoundException.class);
        }
    }

    private static CreateAssignmentRequest request() {
        return new CreateAssignmentRequest(ORDER_ID, DRIVER_ID);
    }

    private static OrderSummary order(OrderStatus status) {
        return new OrderSummary(ORDER_ID, status);
    }

    private static DriverSummary driver(boolean active) {
        return new DriverSummary(DRIVER_ID, "Maria Fernanda Lopez", active);
    }

    private static Assignment persisted(Assignment assignment) {
        Instant ahora = Instant.parse("2026-08-27T15:32:10Z");
        ReflectionTestUtils.setField(assignment, "id", ASSIGNMENT_ID);
        ReflectionTestUtils.setField(assignment, "createdAt", ahora);
        ReflectionTestUtils.setField(assignment, "updatedAt", ahora);
        return assignment;
    }
}
