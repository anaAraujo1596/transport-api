package com.movilidad.transport.assignment.controller;

import com.movilidad.transport.assignment.dto.AssignmentResponse;
import com.movilidad.transport.assignment.dto.CreateAssignmentRequest;
import com.movilidad.transport.assignment.exception.ApiError;
import com.movilidad.transport.assignment.service.AssignmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping(value = "/api/assignments", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Asignaciones", description = "Asignacion de conductores a ordenes de transporte")
public class AssignmentController {

    private final AssignmentService assignmentService;

    public AssignmentController(AssignmentService assignmentService) {
        this.assignmentService = assignmentService;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Asignar un conductor a una orden",
            description = """
                    Antes de registrar la asignacion se verifica contra order-service y
                    driver-service que la orden exista y siga en estado CREATED, y que el conductor
                    exista y este activo. Una orden solo admite una asignacion.""")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Asignacion registrada"),
            @ApiResponse(responseCode = "400", description = "Identificadores ausentes o mal formados",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente o invalido",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "La orden o el conductor no existen",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409",
                    description = "Conductor inactivo, orden fuera de estado CREATED u orden ya asignada",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "502", description = "Un servicio remoto respondio con error",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "503", description = "Un servicio remoto no esta disponible",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public ResponseEntity<AssignmentResponse> create(@Valid @RequestBody CreateAssignmentRequest request) {
        AssignmentResponse asignacion = assignmentService.create(request);

        URI ubicacion = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(asignacion.id())
                .toUri();

        return ResponseEntity.created(ubicacion).body(asignacion);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar una asignacion por id")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Asignacion encontrada"),
            @ApiResponse(responseCode = "400", description = "El id no es un UUID valido",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "No existe una asignacion con ese id",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public AssignmentResponse findById(
            @Parameter(description = "Identificador de la asignacion", example = "c41d8a90-6b2e-4f15-8a77-1d0e9c4b7f32")
            @PathVariable UUID id) {

        return assignmentService.findById(id);
    }
}
