package com.movilidad.transport.order.service;

import com.movilidad.transport.order.dto.CreateOrderRequest;
import com.movilidad.transport.order.dto.OrderFilter;
import com.movilidad.transport.order.dto.OrderResponse;
import com.movilidad.transport.order.dto.UpdateOrderStatusRequest;
import com.movilidad.transport.order.entity.Order;
import com.movilidad.transport.order.entity.OrderStatus;
import com.movilidad.transport.order.exception.ApiException;
import com.movilidad.transport.order.exception.InvalidStatusTransitionException;
import com.movilidad.transport.order.exception.OrderNotFoundException;
import com.movilidad.transport.order.mapper.OrderMapper;
import com.movilidad.transport.order.mapper.OrderMapperImpl;
import com.movilidad.transport.order.repository.OrderRepository;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.LocalDate;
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
class OrderServiceImplTest {

    private static final UUID ORDER_ID = UUID.fromString("3f2a6c58-9c1f-4d3e-8b77-0f5b4a1c9d21");

    @Mock
    private OrderRepository orderRepository;

    // El mapper es codigo generado sin dependencias: se usa el real para validar la conversion completa.
    private final OrderMapper orderMapper = new OrderMapperImpl();

    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderServiceImpl(orderRepository, orderMapper);
    }

    @Nested
    class Creacion {

        @Test
        @DisplayName("La orden se guarda en CREATED y se devuelve con su id")
        void createsOrderInCreatedStatus() {
            when(orderRepository.save(any(Order.class))).thenAnswer(invocation ->
                    persisted(invocation.getArgument(0), ORDER_ID));

            OrderResponse response = orderService.create(new CreateOrderRequest("Toluca", "Queretaro"));

            ArgumentCaptor<Order> captor = ArgumentCaptor.forClass(Order.class);
            verify(orderRepository).save(captor.capture());
            assertThat(captor.getValue().getStatus()).isEqualTo(OrderStatus.CREATED);

            assertThat(response.id()).isEqualTo(ORDER_ID);
            assertThat(response.status()).isEqualTo(OrderStatus.CREATED);
            assertThat(response.origin()).isEqualTo("Toluca");
            assertThat(response.destination()).isEqualTo("Queretaro");
        }
    }

    @Nested
    class Consulta {

        @Test
        void returnsOrderById() {
            when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(existingOrder(OrderStatus.CREATED)));

            assertThat(orderService.findById(ORDER_ID).id()).isEqualTo(ORDER_ID);
        }

        @Test
        @DisplayName("Un id inexistente lanza OrderNotFoundException")
        void failsWhenOrderDoesNotExist() {
            when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> orderService.findById(ORDER_ID))
                    .isInstanceOf(OrderNotFoundException.class)
                    .hasMessageContaining(ORDER_ID.toString());
        }
    }

    @Nested
    class CambioDeEstado {

        @Test
        void appliesValidTransition() {
            Order order = existingOrder(OrderStatus.CREATED);
            when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order));

            OrderResponse response = orderService
                    .changeStatus(ORDER_ID, new UpdateOrderStatusRequest(OrderStatus.IN_TRANSIT));

            assertThat(response.status()).isEqualTo(OrderStatus.IN_TRANSIT);
            assertThat(order.getStatus()).isEqualTo(OrderStatus.IN_TRANSIT);
        }

        @Test
        @DisplayName("Se completa el recorrido CREATED -> IN_TRANSIT -> DELIVERED")
        void completesTheFullDeliveryFlow() {
            Order order = existingOrder(OrderStatus.IN_TRANSIT);
            when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order));

            OrderResponse response = orderService
                    .changeStatus(ORDER_ID, new UpdateOrderStatusRequest(OrderStatus.DELIVERED));

            assertThat(response.status()).isEqualTo(OrderStatus.DELIVERED);
        }

        @Test
        @DisplayName("La entidad gestionada se sincroniza sin llamar a save")
        void doesNotCallSaveOnManagedEntity() {
            when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(existingOrder(OrderStatus.CREATED)));

            orderService.changeStatus(ORDER_ID, new UpdateOrderStatusRequest(OrderStatus.IN_TRANSIT));

            verify(orderRepository, never()).save(any(Order.class));
        }

        @Test
        @DisplayName("Una transicion invalida no modifica la orden ni la persiste")
        void rejectsInvalidTransition() {
            Order order = existingOrder(OrderStatus.CREATED);
            when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order));

            assertThatThrownBy(() -> orderService
                    .changeStatus(ORDER_ID, new UpdateOrderStatusRequest(OrderStatus.DELIVERED)))
                    .isInstanceOf(InvalidStatusTransitionException.class)
                    .hasMessageContaining("CREATED")
                    .hasMessageContaining("DELIVERED");

            assertThat(order.getStatus()).isEqualTo(OrderStatus.CREATED);
            verify(orderRepository, never()).save(any(Order.class));
        }

        @Test
        @DisplayName("Repetir el estado actual tampoco es una transicion valida")
        void rejectsTransitionToTheSameStatus() {
            when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(existingOrder(OrderStatus.IN_TRANSIT)));

            assertThatThrownBy(() -> orderService
                    .changeStatus(ORDER_ID, new UpdateOrderStatusRequest(OrderStatus.IN_TRANSIT)))
                    .isInstanceOf(InvalidStatusTransitionException.class);
        }

        @Test
        void rejectsChangeOnFinalStatus() {
            Order order = existingOrder(OrderStatus.DELIVERED);
            when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order));

            assertThatThrownBy(() -> orderService
                    .changeStatus(ORDER_ID, new UpdateOrderStatusRequest(OrderStatus.CANCELLED)))
                    .isInstanceOf(InvalidStatusTransitionException.class)
                    .hasMessageContaining("final");
        }

        @Test
        void failsWhenOrderDoesNotExist() {
            when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> orderService
                    .changeStatus(ORDER_ID, new UpdateOrderStatusRequest(OrderStatus.IN_TRANSIT)))
                    .isInstanceOf(OrderNotFoundException.class);
        }
    }

    /**
     * La cancelacion es la salida de emergencia del flujo y se puede pedir desde los dos estados
     * activos, por eso se prueba aparte del resto de transiciones.
     */
    @Nested
    class Cancelacion {

        @Test
        @DisplayName("Se cancela una orden recien creada")
        void cancelsOrderInCreatedStatus() {
            Order order = existingOrder(OrderStatus.CREATED);
            when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order));

            OrderResponse response = orderService
                    .changeStatus(ORDER_ID, new UpdateOrderStatusRequest(OrderStatus.CANCELLED));

            assertThat(response.status()).isEqualTo(OrderStatus.CANCELLED);
            assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        }

        @Test
        @DisplayName("Se cancela una orden que ya iba en ruta")
        void cancelsOrderInTransit() {
            Order order = existingOrder(OrderStatus.IN_TRANSIT);
            when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order));

            OrderResponse response = orderService
                    .changeStatus(ORDER_ID, new UpdateOrderStatusRequest(OrderStatus.CANCELLED));

            assertThat(response.status()).isEqualTo(OrderStatus.CANCELLED);
        }

        @Test
        @DisplayName("Una orden entregada ya no se puede cancelar")
        void doesNotCancelDeliveredOrder() {
            Order order = existingOrder(OrderStatus.DELIVERED);
            when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order));

            assertThatThrownBy(() -> orderService
                    .changeStatus(ORDER_ID, new UpdateOrderStatusRequest(OrderStatus.CANCELLED)))
                    .isInstanceOf(InvalidStatusTransitionException.class);

            assertThat(order.getStatus()).isEqualTo(OrderStatus.DELIVERED);
        }

        @Test
        @DisplayName("Una orden cancelada no se puede reactivar")
        void doesNotReactivateCancelledOrder() {
            when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(existingOrder(OrderStatus.CANCELLED)));

            assertThatThrownBy(() -> orderService
                    .changeStatus(ORDER_ID, new UpdateOrderStatusRequest(OrderStatus.IN_TRANSIT)))
                    .isInstanceOf(InvalidStatusTransitionException.class)
                    .hasMessageContaining("final");
        }
    }

    @Nested
    class Listado {

        @Test
        @DisplayName("El filtro se traduce a una Specification y el resultado se mapea a DTO")
        void searchesWithSpecification() {
            Pageable pageable = PageRequest.of(0, 20);
            when(orderRepository.findAll(any(Specification.class), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(existingOrder(OrderStatus.IN_TRANSIT)), pageable, 1));

            OrderFilter filter = new OrderFilter(OrderStatus.IN_TRANSIT, LocalDate.of(2026, 8, 1),
                    LocalDate.of(2026, 8, 31), "toluca", null);

            Page<OrderResponse> page = orderService.search(filter, pageable);

            assertThat(page.getTotalElements()).isEqualTo(1);
            assertThat(page.getContent()).singleElement()
                    .satisfies(response -> assertThat(response.status()).isEqualTo(OrderStatus.IN_TRANSIT));

            ArgumentCaptor<Specification<Order>> captor = ArgumentCaptor.forClass(Specification.class);
            verify(orderRepository).findAll(captor.capture(), any(Pageable.class));
            assertThat(captor.getValue()).isNotNull();
        }

        @Test
        void searchesWithoutFiltersWhenAllCriteriaAreNull() {
            Pageable pageable = PageRequest.of(0, 20);
            when(orderRepository.findAll(any(Specification.class), any(Pageable.class)))
                    .thenReturn(Page.empty(pageable));

            Page<OrderResponse> page = orderService
                    .search(new OrderFilter(null, null, null, null, null), pageable);

            assertThat(page).isEmpty();
        }
    }

    /**
     * El servicio no captura los fallos de persistencia: los deja subir para que sea el
     * manejador global quien decida el codigo HTTP. Estas pruebas fijan esa decision, de modo
     * que un try/catch que se trague el error falle aqui y no en produccion.
     */
    @Nested
    class FallosDeInfraestructura {

        @Test
        @DisplayName("Un fallo de integridad al guardar se propaga sin envolver")
        void propagatesIntegrityViolationOnCreate() {
            when(orderRepository.save(any(Order.class)))
                    .thenThrow(new DataIntegrityViolationException("origin no puede ser nulo"));

            assertThatThrownBy(() -> orderService.create(new CreateOrderRequest("Toluca", "Queretaro")))
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .isNotInstanceOf(ApiException.class);
        }

        @Test
        @DisplayName("Si la base no responde, la consulta no se convierte en un 404")
        void doesNotDisguiseDatabaseFailureAsNotFound() {
            when(orderRepository.findById(ORDER_ID))
                    .thenThrow(new DataAccessResourceFailureException("conexion perdida"));

            assertThatThrownBy(() -> orderService.findById(ORDER_ID))
                    .isInstanceOf(DataAccessResourceFailureException.class)
                    .isNotInstanceOf(OrderNotFoundException.class);
        }

        @Test
        @DisplayName("Un fallo al leer la orden aborta el cambio de estado")
        void abortsStatusChangeWhenReadFails() {
            when(orderRepository.findById(ORDER_ID))
                    .thenThrow(new DataAccessResourceFailureException("conexion perdida"));

            assertThatThrownBy(() -> orderService
                    .changeStatus(ORDER_ID, new UpdateOrderStatusRequest(OrderStatus.IN_TRANSIT)))
                    .isInstanceOf(DataAccessResourceFailureException.class);

            verify(orderRepository, never()).save(any(Order.class));
        }

        @Test
        void propagatesFailureOnSearch() {
            when(orderRepository.findAll(any(Specification.class), any(Pageable.class)))
                    .thenThrow(new DataAccessResourceFailureException("conexion perdida"));

            assertThatThrownBy(() -> orderService
                    .search(new OrderFilter(null, null, null, null, null), PageRequest.of(0, 20)))
                    .isInstanceOf(DataAccessResourceFailureException.class);
        }
    }

    private static Order existingOrder(OrderStatus status) {
        Order order = persisted(new Order("Toluca", "Queretaro"), ORDER_ID);
        if (status != OrderStatus.CREATED) {
            avanzarHasta(order, status);
        }
        return order;
    }

    /**
     * Lleva la orden al estado buscado respetando el flujo, para no falsear el punto de partida.
     */
    private static void avanzarHasta(Order order, OrderStatus objetivo) {
        if (objetivo == OrderStatus.DELIVERED) {
            order.changeStatusTo(OrderStatus.IN_TRANSIT);
        }
        order.changeStatusTo(objetivo);
    }

    private static Order persisted(Order order, UUID id) {
        Instant ahora = Instant.parse("2026-08-27T15:32:10Z");
        ReflectionTestUtils.setField(order, "id", id);
        ReflectionTestUtils.setField(order, "createdAt", ahora);
        ReflectionTestUtils.setField(order, "updatedAt", ahora);
        return order;
    }
}

