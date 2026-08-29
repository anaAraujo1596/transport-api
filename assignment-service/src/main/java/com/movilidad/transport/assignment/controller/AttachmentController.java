package com.movilidad.transport.assignment.controller;

import com.movilidad.transport.assignment.dto.AttachmentResponse;
import com.movilidad.transport.assignment.exception.ApiError;
import com.movilidad.transport.assignment.service.AttachmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping(value = "/api/assignments/{assignmentId}/attachments", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Adjuntos", description = "Documentos e imagenes asociados a una asignacion")
public class AttachmentController {

    private final AttachmentService attachmentService;

    public AttachmentController(AttachmentService attachmentService) {
        this.attachmentService = attachmentService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Adjuntar un archivo a la asignacion",
            description = """
                    Acepta un PDF (application/pdf) o una imagen PNG o JPG (image/png, image/jpeg).
                    Se verifica la extension, el tipo de contenido declarado, que ambos coincidan,
                    que el contenido real corresponda al formato y que no exceda el tamano maximo
                    configurado. El tipo de adjunto se deduce del archivo, no lo elige el cliente.

                    La respuesta solo devuelve los metadatos: el binario se guarda en el directorio
                    de adjuntos del servicio, nunca en la base de datos.""")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Archivo adjuntado"),
            @ApiResponse(responseCode = "400",
                    description = "Archivo vacio, extension o tipo de contenido no permitidos, o contenido que no corresponde",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente o invalido",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "No existe una asignacion con ese id",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "413", description = "El archivo excede el tamano maximo",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public AttachmentResponse attach(
            @Parameter(description = "Identificador de la asignacion", example = "c41d8a90-6b2e-4f15-8a77-1d0e9c4b7f32")
            @PathVariable UUID assignmentId,

            @Parameter(description = "Archivo PDF, PNG o JPG",
                    content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE))
            @RequestPart("file") MultipartFile file) {

        return attachmentService.attach(assignmentId, file);
    }

    @GetMapping
    @Operation(summary = "Listar los adjuntos de una asignacion",
            description = "Devuelve los metadatos de los archivos, en el orden en que se subieron.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Listado de adjuntos"),
            @ApiResponse(responseCode = "404", description = "No existe una asignacion con ese id",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public List<AttachmentResponse> findByAssignment(
            @Parameter(description = "Identificador de la asignacion", example = "c41d8a90-6b2e-4f15-8a77-1d0e9c4b7f32")
            @PathVariable UUID assignmentId) {

        return attachmentService.findByAssignment(assignmentId);
    }
}
