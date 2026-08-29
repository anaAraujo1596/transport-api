package com.movilidad.transport.driver.controller;

import com.movilidad.transport.driver.dto.CreateDriverRequest;
import com.movilidad.transport.driver.dto.DriverResponse;
import com.movilidad.transport.driver.exception.ApiError;
import com.movilidad.transport.driver.service.DriverService;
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
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping(value = "/api/drivers", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Conductores", description = "Registro y consulta de conductores de la flota")
public class DriverController {

    private final DriverService driverService;

    public DriverController(DriverService driverService) {
        this.driverService = driverService;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Registrar un conductor",
            description = """
                    Da de alta un conductor activo. El numero de licencia se normaliza en mayusculas
                    y no puede repetirse.""")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Conductor registrado"),
            @ApiResponse(responseCode = "400", description = "Nombre o licencia invalidos",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente o invalido",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "El numero de licencia ya esta registrado",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public ResponseEntity<DriverResponse> create(@Valid @RequestBody CreateDriverRequest request) {
        DriverResponse conductor = driverService.create(request);

        URI ubicacion = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(conductor.id())
                .toUri();

        return ResponseEntity.created(ubicacion).body(conductor);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar un conductor por id",
            description = "Es la consulta que usa el assignment-service para verificar si el conductor esta activo.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Conductor encontrado"),
            @ApiResponse(responseCode = "400", description = "El id no es un UUID valido",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "No existe un conductor con ese id",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public DriverResponse findById(
            @Parameter(description = "Identificador del conductor", example = "9b7c1e44-2f30-4a86-9c0d-5b2e8f7a3d10")
            @PathVariable UUID id) {

        return driverService.findById(id);
    }

    @GetMapping("/active")
    @Operation(summary = "Listar conductores activos",
            description = """
                    Devuelve los conductores disponibles para recibir asignaciones, ordenados por
                    nombre. La lista es acotada por naturaleza, por eso no se pagina.""")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Listado de conductores activos"),
            @ApiResponse(responseCode = "401", description = "Token ausente o invalido",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public List<DriverResponse> findActive() {
        return driverService.findActive();
    }
}
