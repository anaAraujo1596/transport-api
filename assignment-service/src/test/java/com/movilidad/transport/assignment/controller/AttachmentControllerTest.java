package com.movilidad.transport.assignment.controller;

import com.movilidad.transport.assignment.dto.AttachmentResponse;
import com.movilidad.transport.assignment.entity.AttachmentType;
import com.movilidad.transport.assignment.exception.AssignmentNotFoundException;
import com.movilidad.transport.assignment.exception.AttachmentTooLargeException;
import com.movilidad.transport.assignment.exception.InvalidAttachmentException;
import com.movilidad.transport.assignment.service.AttachmentService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * La seguridad se desactiva para aislar el contrato HTTP del controlador.
 */
@WebMvcTest(AttachmentController.class)
@AutoConfigureMockMvc(addFilters = false)
class AttachmentControllerTest {

    private static final UUID ASSIGNMENT_ID = UUID.fromString("c41d8a90-6b2e-4f15-8a77-1d0e9c4b7f32");
    private static final UUID ATTACHMENT_ID = UUID.fromString("5e0b3d21-77af-4c69-9d1a-6b8e2f0c4a75");
    private static final String URL = "/api/assignments/{assignmentId}/attachments";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AttachmentService attachmentService;

    @Test
    @DisplayName("Subir un PDF devuelve 201 con los metadatos, sin el binario")
    void attachesPdf() throws Exception {
        when(attachmentService.attach(eq(ASSIGNMENT_ID), any())).thenReturn(response(AttachmentType.PDF));

        mockMvc.perform(multipart(URL, ASSIGNMENT_ID)
                        .file(new MockMultipartFile("file", "carta-porte.pdf",
                                MediaType.APPLICATION_PDF_VALUE, "%PDF-1.7".getBytes())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(ATTACHMENT_ID.toString()))
                .andExpect(jsonPath("$.type").value("PDF"))
                .andExpect(jsonPath("$.originalFilename").value("carta-porte.pdf"))
                .andExpect(jsonPath("$.contentType").value("application/pdf"))
                .andExpect(jsonPath("$.sizeInBytes").value(8));
    }

    @Test
    void attachesImage() throws Exception {
        when(attachmentService.attach(eq(ASSIGNMENT_ID), any())).thenReturn(response(AttachmentType.IMAGE));

        mockMvc.perform(multipart(URL, ASSIGNMENT_ID)
                        .file(new MockMultipartFile("file", "evidencia.png",
                                MediaType.IMAGE_PNG_VALUE, new byte[]{(byte) 0x89, 'P', 'N', 'G'})))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("IMAGE"));
    }

    @Test
    @DisplayName("Un archivo rechazado por el validador devuelve 400")
    void returns400OnInvalidFile() throws Exception {
        when(attachmentService.attach(eq(ASSIGNMENT_ID), any()))
                .thenThrow(new InvalidAttachmentException("El tipo de contenido 'text/plain' no esta permitido"));

        mockMvc.perform(multipart(URL, ASSIGNMENT_ID)
                        .file(new MockMultipartFile("file", "nota.txt",
                                MediaType.TEXT_PLAIN_VALUE, "hola".getBytes())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ATTACHMENT"))
                .andExpect(jsonPath("$.message").value(containsString("text/plain")));
    }

    @Test
    @DisplayName("Un archivo demasiado grande devuelve 413")
    void returns413OnOversizedFile() throws Exception {
        when(attachmentService.attach(eq(ASSIGNMENT_ID), any()))
                .thenThrow(new AttachmentTooLargeException(6_000_000, 5_242_880));

        mockMvc.perform(multipart(URL, ASSIGNMENT_ID)
                        .file(new MockMultipartFile("file", "grande.pdf",
                                MediaType.APPLICATION_PDF_VALUE, "%PDF".getBytes())))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.code").value("ATTACHMENT_TOO_LARGE"));
    }

    @Test
    void returns404WhenAssignmentDoesNotExist() throws Exception {
        when(attachmentService.attach(eq(ASSIGNMENT_ID), any()))
                .thenThrow(new AssignmentNotFoundException(ASSIGNMENT_ID));

        mockMvc.perform(multipart(URL, ASSIGNMENT_ID)
                        .file(new MockMultipartFile("file", "carta.pdf",
                                MediaType.APPLICATION_PDF_VALUE, "%PDF".getBytes())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ASSIGNMENT_NOT_FOUND"));
    }

    @Test
    @DisplayName("Si falta la parte 'file' se devuelve 400 sin llamar al servicio")
    void returns400WhenFilePartIsMissing() throws Exception {
        mockMvc.perform(multipart(URL, ASSIGNMENT_ID)
                        .file(new MockMultipartFile("documento", "carta.pdf",
                                MediaType.APPLICATION_PDF_VALUE, "%PDF".getBytes())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_MULTIPART_REQUEST"));

        verify(attachmentService, never()).attach(any(), any());
    }

    @Test
    void returns400WhenAssignmentIdIsNotAUuid() throws Exception {
        mockMvc.perform(multipart(URL, "no-es-uuid")
                        .file(new MockMultipartFile("file", "carta.pdf",
                                MediaType.APPLICATION_PDF_VALUE, "%PDF".getBytes())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_UUID"));
    }

    @Test
    void listsAttachments() throws Exception {
        when(attachmentService.findByAssignment(ASSIGNMENT_ID))
                .thenReturn(List.of(response(AttachmentType.PDF), response(AttachmentType.IMAGE)));

        mockMvc.perform(get(URL, ASSIGNMENT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].type").value("PDF"))
                .andExpect(jsonPath("$[1].type").value("IMAGE"));
    }

    @Test
    @DisplayName("Una asignacion sin adjuntos devuelve un arreglo vacio")
    void listsEmptyWhenThereAreNoAttachments() throws Exception {
        when(attachmentService.findByAssignment(ASSIGNMENT_ID)).thenReturn(List.of());

        mockMvc.perform(get(URL, ASSIGNMENT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    private static AttachmentResponse response(AttachmentType type) {
        return type == AttachmentType.PDF
                ? new AttachmentResponse(ATTACHMENT_ID, type, "carta-porte.pdf", "application/pdf", 8,
                Instant.parse("2026-08-27T15:32:10Z"))
                : new AttachmentResponse(ATTACHMENT_ID, type, "evidencia.png", "image/png", 4,
                Instant.parse("2026-08-27T15:32:10Z"));
    }
}
