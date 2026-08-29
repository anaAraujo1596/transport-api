package com.movilidad.transport.order.dto;

import com.movilidad.transport.order.entity.OrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * Criterios opcionales del listado de ordenes. Cualquier combinacion es valida y los campos
 * nulos simplemente no filtran.
 * <p>
 * El rango de fechas se interpreta sobre {@code createdAt} en UTC y es inclusivo en ambos
 * extremos: {@code createdFrom=2026-08-01&createdTo=2026-08-01} devuelve todo ese dia.
 */
@Schema(name = "OrderFilter", description = "Filtros opcionales para el listado de ordenes")
public record OrderFilter(

        @Schema(description = "Estado exacto de la orden", example = "IN_TRANSIT")
        OrderStatus status,

        @Schema(description = "Fecha de creacion desde (inclusive)", example = "2026-08-01")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate createdFrom,

        @Schema(description = "Fecha de creacion hasta (inclusive)", example = "2026-08-31")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate createdTo,

        @Schema(description = "Coincidencia parcial del origen, sin distinguir mayusculas", example = "insurgentes")
        @Size(max = 150, message = "El origen no puede exceder {max} caracteres")
        String origin,

        @Schema(description = "Coincidencia parcial del destino, sin distinguir mayusculas", example = "naucalpan")
        @Size(max = 150, message = "El destino no puede exceder {max} caracteres")
        String destination) {

    public OrderFilter {
        origin = blankToNull(origin);
        destination = blankToNull(destination);
    }

    @AssertTrue(message = "La fecha inicial no puede ser posterior a la final")
    @Schema(hidden = true)
    public boolean isDateRangeValid() {
        return createdFrom == null || createdTo == null || !createdFrom.isAfter(createdTo);
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
