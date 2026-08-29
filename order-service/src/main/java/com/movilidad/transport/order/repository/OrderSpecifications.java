package com.movilidad.transport.order.repository;

import com.movilidad.transport.order.dto.OrderFilter;
import com.movilidad.transport.order.entity.Order;
import com.movilidad.transport.order.entity.OrderStatus;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Predicados reutilizables del listado de ordenes. Cada filtro es independiente y se combinan
 * con AND, de modo que los criterios que llegan nulos no agregan condiciones a la consulta.
 */
public final class OrderSpecifications {

    private static final String STATUS = "status";
    private static final String ORIGIN = "origin";
    private static final String DESTINATION = "destination";
    private static final String CREATED_AT = "createdAt";

    /** Caracter de escape para que un % o un _ tecleados por el usuario no actuen como comodin. */
    private static final char ESCAPE = '!';

    private OrderSpecifications() {
    }

    public static Specification<Order> from(OrderFilter filter) {
        List<Specification<Order>> specifications = new ArrayList<>();

        if (filter.status() != null) {
            specifications.add(hasStatus(filter.status()));
        }
        if (filter.createdFrom() != null) {
            specifications.add(createdFrom(filter.createdFrom()));
        }
        if (filter.createdTo() != null) {
            specifications.add(createdTo(filter.createdTo()));
        }
        if (filter.origin() != null) {
            specifications.add(originContains(filter.origin()));
        }
        if (filter.destination() != null) {
            specifications.add(destinationContains(filter.destination()));
        }

        return Specification.allOf(specifications);
    }

    public static Specification<Order> hasStatus(OrderStatus status) {
        return (root, query, cb) -> cb.equal(root.get(STATUS), status);
    }

    /** Desde el primer instante del dia indicado, en UTC. */
    public static Specification<Order> createdFrom(LocalDate date) {
        Instant desde = date.atStartOfDay(ZoneOffset.UTC).toInstant();
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get(CREATED_AT), desde);
    }

    /** Hasta el final del dia indicado: se compara contra el inicio del dia siguiente, excluyendolo. */
    public static Specification<Order> createdTo(LocalDate date) {
        Instant hasta = date.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        return (root, query, cb) -> cb.lessThan(root.get(CREATED_AT), hasta);
    }

    public static Specification<Order> originContains(String value) {
        String pattern = containsPattern(value);
        return (root, query, cb) -> cb.like(cb.lower(root.get(ORIGIN)), pattern, ESCAPE);
    }

    public static Specification<Order> destinationContains(String value) {
        String pattern = containsPattern(value);
        return (root, query, cb) -> cb.like(cb.lower(root.get(DESTINATION)), pattern, ESCAPE);
    }

    private static String containsPattern(String value) {
        String escaped = value.toLowerCase(Locale.ROOT)
                .replace(String.valueOf(ESCAPE), ESCAPE + "" + ESCAPE)
                .replace("%", ESCAPE + "%")
                .replace("_", ESCAPE + "_");
        return "%" + escaped + "%";
    }
}
