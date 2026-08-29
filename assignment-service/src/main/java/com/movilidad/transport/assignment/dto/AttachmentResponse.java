package com.movilidad.transport.assignment.dto;

import com.movilidad.transport.assignment.entity.AttachmentType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

/**
 * Metadatos del adjunto. No incluye el contenido del archivo ni la ruta en disco: la primera
 * es innecesaria en una respuesta de alta y la segunda es informacion interna del servicio.
 */
@Schema(name = "AttachmentResponse", description = "Archivo adjunto a una asignacion")
public record AttachmentResponse(

        @Schema(example = "5e0b3d21-77af-4c69-9d1a-6b8e2f0c4a75")
        UUID id,

        @Schema(example = "PDF")
        AttachmentType type,

        @Schema(description = "Nombre con el que se subio el archivo", example = "carta-porte.pdf")
        String originalFilename,

        @Schema(example = "application/pdf")
        String contentType,

        @Schema(description = "Tamano en bytes", example = "184320")
        long sizeInBytes,

        @Schema(example = "2026-08-27T15:32:10.114Z")
        Instant createdAt) {
}
