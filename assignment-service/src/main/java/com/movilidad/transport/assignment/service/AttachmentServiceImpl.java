package com.movilidad.transport.assignment.service;

import com.movilidad.transport.assignment.dto.AttachmentResponse;
import com.movilidad.transport.assignment.entity.Assignment;
import com.movilidad.transport.assignment.entity.Attachment;
import com.movilidad.transport.assignment.exception.AssignmentNotFoundException;
import com.movilidad.transport.assignment.mapper.AttachmentMapper;
import com.movilidad.transport.assignment.repository.AssignmentRepository;
import com.movilidad.transport.assignment.repository.AttachmentRepository;
import com.movilidad.transport.assignment.service.AttachmentValidator.ValidatedAttachment;
import com.movilidad.transport.assignment.storage.AttachmentStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@Service
public class AttachmentServiceImpl implements AttachmentService {

    private static final Logger log = LoggerFactory.getLogger(AttachmentServiceImpl.class);

    private final AssignmentRepository assignmentRepository;
    private final AttachmentRepository attachmentRepository;
    private final AttachmentMapper attachmentMapper;
    private final AttachmentValidator validator;
    private final AttachmentStorage storage;

    public AttachmentServiceImpl(AssignmentRepository assignmentRepository,
                                 AttachmentRepository attachmentRepository,
                                 AttachmentMapper attachmentMapper,
                                 AttachmentValidator validator,
                                 AttachmentStorage storage) {
        this.assignmentRepository = assignmentRepository;
        this.attachmentRepository = attachmentRepository;
        this.attachmentMapper = attachmentMapper;
        this.validator = validator;
        this.storage = storage;
    }

    /**
     * El archivo se escribe antes de registrar sus metadatos, asi que si el registro falla queda
     * un archivo sin dueno en disco. Por eso el borrado compensatorio: preferimos perder el
     * archivo a acumular basura que nadie sabe a que asignacion pertenecia.
     */
    @Override
    public AttachmentResponse attach(UUID assignmentId, MultipartFile file) {
        Assignment assignment = assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new AssignmentNotFoundException(assignmentId));

        ValidatedAttachment validated = validator.validate(file);
        String storedFilename = storage.store(file, validated.extension());

        try {
            Attachment attachment = attachmentRepository.save(new Attachment(
                    assignment,
                    validated.type(),
                    validated.originalFilename(),
                    storedFilename,
                    validated.contentType(),
                    validated.sizeInBytes()));

            log.info("Adjunto {} registrado en la asignacion {}: tipo={} nombre='{}' bytes={}",
                    attachment.getId(), assignmentId, validated.type(),
                    validated.originalFilename(), validated.sizeInBytes());

            return attachmentMapper.toResponse(attachment);

        } catch (RuntimeException ex) {
            log.error("Fallo el registro del adjunto de la asignacion {}; se descarta el archivo {}",
                    assignmentId, storedFilename);
            storage.delete(storedFilename);
            throw ex;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<AttachmentResponse> findByAssignment(UUID assignmentId) {
        if (!assignmentRepository.existsById(assignmentId)) {
            throw new AssignmentNotFoundException(assignmentId);
        }
        return attachmentMapper.toResponseList(
                attachmentRepository.findByAssignmentIdOrderByCreatedAtAsc(assignmentId));
    }
}
