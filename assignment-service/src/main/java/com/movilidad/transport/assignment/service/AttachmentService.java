package com.movilidad.transport.assignment.service;

import com.movilidad.transport.assignment.dto.AttachmentResponse;
import com.movilidad.transport.assignment.exception.AssignmentNotFoundException;
import com.movilidad.transport.assignment.exception.AttachmentTooLargeException;
import com.movilidad.transport.assignment.exception.InvalidAttachmentException;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

public interface AttachmentService {

    /**
     * Valida el archivo, lo guarda en el directorio configurado y registra sus metadatos.
     *
     * @throws AssignmentNotFoundException  si la asignacion no existe
     * @throws InvalidAttachmentException   si la extension, el tipo de contenido o el contenido no son validos
     * @throws AttachmentTooLargeException  si excede el tamano maximo configurado
     */
    AttachmentResponse attach(UUID assignmentId, MultipartFile file);

    /**
     * @throws AssignmentNotFoundException si la asignacion no existe
     */
    List<AttachmentResponse> findByAssignment(UUID assignmentId);
}
