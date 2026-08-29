package com.movilidad.transport.order.controller;

import com.movilidad.transport.order.dto.CreateOrderRequest;
import com.movilidad.transport.order.dto.OrderFilter;
import com.movilidad.transport.order.dto.OrderResponse;
import com.movilidad.transport.order.dto.UpdateOrderStatusRequest;
import com.movilidad.transport.order.exception.ApiError;
import com.movilidad.transport.order.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping(value = "/api/orders", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Ordenes", description = "Alta, consulta y seguimiento de ordenes de transporte")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Crear una orden",
            description = "Registra una orden nueva. El estado inicial siempre es CREATED, no se recibe del cliente.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Orden creada"),
            @ApiResponse(responseCode = "400", description = "Origen o destino invalidos",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente o invalido",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public ResponseEntity<OrderResponse> create(@Valid @RequestBody CreateOrderRequest request) {
        OrderResponse orden = orderService.create(request);

        URI ubicacion = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(orden.id())
                .toUri();

        return ResponseEntity.created(ubicacion).body(orden);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar una orden por id")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Orden encontrada"),
            @ApiResponse(responseCode = "400", description = "El id no es un UUID valido",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "No existe una orden con ese id",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public OrderResponse findById(
            @Parameter(description = "Identificador de la orden", example = "3f2a6c58-9c1f-4d3e-8b77-0f5b4a1c9d21")
            @PathVariable UUID id) {

        return orderService.findById(id);
    }

    @GetMapping
    @Operation(summary = "Listar ordenes",
            description = """
                    Devuelve las ordenes paginadas. Todos los filtros son opcionales y se combinan con AND:
                    los que no se envian no restringen la busqueda. El rango de fechas aplica sobre la fecha
                    de creacion en UTC e incluye ambos extremos.""")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Listado paginado"),
            @ApiResponse(responseCode = "400", description = "Filtros invalidos, por ejemplo un rango de fechas al reves",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public PagedModel<OrderResponse> search(
            @Valid @ParameterObject OrderFilter filter,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {

        Page<OrderResponse> pagina = orderService.search(filter, pageable);
        return new PagedModel<>(pagina);
    }

    @PatchMapping(value = "/{id}/status", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Cambiar el estado de una orden",
            description = """
                    Transiciones permitidas: CREATED a IN_TRANSIT o CANCELLED, e IN_TRANSIT a DELIVERED o
                    CANCELLED. DELIVERED y CANCELLED son estados finales.""")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Estado actualizado"),
            @ApiResponse(responseCode = "400", description = "Estado inexistente o id mal formado",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "No existe una orden con ese id",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "La transicion de estado no esta permitida",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public OrderResponse changeStatus(
            @Parameter(description = "Identificador de la orden", example = "3f2a6c58-9c1f-4d3e-8b77-0f5b4a1c9d21")
            @PathVariable UUID id,
            @Valid @RequestBody UpdateOrderStatusRequest request) {

        return orderService.changeStatus(id, request);
    }
}
