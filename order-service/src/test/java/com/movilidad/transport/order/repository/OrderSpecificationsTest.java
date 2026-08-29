package com.movilidad.transport.order.repository;

import com.movilidad.transport.order.dto.OrderFilter;
import com.movilidad.transport.order.entity.Order;
import com.movilidad.transport.order.entity.OrderStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifica que los filtros opcionales se traduzcan a SQL correcto. Se ejecuta contra la base
 * en memoria del perfil de pruebas.
 */
@DataJpaTest
@ActiveProfiles("test")
class OrderSpecificationsTest {

    private static final Pageable PRIMERA_PAGINA = PageRequest.of(0, 20, Sort.by("createdAt"));

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private OrderRepository orderRepository;

    @BeforeEach
    void cargarOrdenes() {
        persist("Av. Insurgentes Sur 1602, CDMX", "Naucalpan, Edo. Mex.", OrderStatus.CREATED);
        persist("Toluca, Edo. Mex.", "Queretaro, Qro.", OrderStatus.IN_TRANSIT);
        persist("Guadalajara, Jal.", "Monterrey, N.L.", OrderStatus.CANCELLED);
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    @DisplayName("Sin filtros devuelve todas las ordenes")
    void returnsEverythingWhenFilterIsEmpty() {
        var resultado = buscar(new OrderFilter(null, null, null, null, null));

        assertThat(resultado).hasSize(3);
    }

    @Test
    void filtersByStatus() {
        var resultado = buscar(new OrderFilter(OrderStatus.IN_TRANSIT, null, null, null, null));

        assertThat(resultado).singleElement()
                .satisfies(order -> assertThat(order.getOrigin()).startsWith("Toluca"));
    }

    @Test
    @DisplayName("El origen filtra por coincidencia parcial sin distinguir mayusculas")
    void filtersByOriginIgnoringCase() {
        var resultado = buscar(new OrderFilter(null, null, null, "INSURGENTES", null));

        assertThat(resultado).singleElement()
                .satisfies(order -> assertThat(order.getDestination()).startsWith("Naucalpan"));
    }

    @Test
    void filtersByDestination() {
        var resultado = buscar(new OrderFilter(null, null, null, null, "monterrey"));

        assertThat(resultado).hasSize(1);
    }

    @Test
    @DisplayName("Los comodines que teclee el usuario se tratan como texto literal")
    void escapesLikeWildcards() {
        var resultado = buscar(new OrderFilter(null, null, null, "%", null));

        assertThat(resultado).isEmpty();
    }

    @Test
    void combinesSeveralFiltersWithAnd() {
        var resultado = buscar(new OrderFilter(OrderStatus.CREATED, null, null, "insurgentes", "naucalpan"));

        assertThat(resultado).hasSize(1);

        var sinCoincidencia = buscar(
                new OrderFilter(OrderStatus.CANCELLED, null, null, "insurgentes", null));

        assertThat(sinCoincidencia).isEmpty();
    }

    @Test
    @DisplayName("El rango de fechas incluye ambos extremos")
    void filtersByCreationDateRange() {
        LocalDate hoy = LocalDate.now(ZoneOffset.UTC);

        assertThat(buscar(new OrderFilter(null, hoy, hoy, null, null))).hasSize(3);
        assertThat(buscar(new OrderFilter(null, hoy.minusDays(1), hoy.plusDays(1), null, null))).hasSize(3);
    }

    @Test
    void excludesOrdersOutsideTheDateRange() {
        LocalDate hoy = LocalDate.now(ZoneOffset.UTC);

        assertThat(buscar(new OrderFilter(null, null, hoy.minusDays(1), null, null))).isEmpty();
        assertThat(buscar(new OrderFilter(null, hoy.plusDays(1), null, null, null))).isEmpty();
    }

    private List<Order> buscar(OrderFilter filter) {
        return orderRepository.findAll(OrderSpecifications.from(filter), PRIMERA_PAGINA).getContent();
    }

    private void persist(String origin, String destination, OrderStatus status) {
        Order order = new Order(origin, destination);
        if (status == OrderStatus.IN_TRANSIT || status == OrderStatus.DELIVERED) {
            order.changeStatusTo(OrderStatus.IN_TRANSIT);
        }
        if (status == OrderStatus.DELIVERED || status == OrderStatus.CANCELLED) {
            order.changeStatusTo(status);
        }
        entityManager.persist(order);
    }
}
