package com.movilidad.transport.assignment.service;

import com.movilidad.transport.assignment.config.AttachmentProperties;
import com.movilidad.transport.assignment.dto.AttachmentResponse;
import com.movilidad.transport.assignment.entity.Assignment;
import com.movilidad.transport.assignment.entity.Attachment;
import com.movilidad.transport.assignment.entity.AttachmentType;
import com.movilidad.transport.assignment.exception.AssignmentNotFoundException;
import com.movilidad.transport.assignment.exception.AttachmentTooLargeException;
import com.movilidad.transport.assignment.exception.InvalidAttachmentException;
import com.movilidad.transport.assignment.mapper.AttachmentMapper;
import com.movilidad.transport.assignment.mapper.AttachmentMapperImpl;
import com.movilidad.transport.assignment.repository.AssignmentRepository;
import com.movilidad.transport.assignment.repository.AttachmentRepository;
import com.movilidad.transport.assignment.storage.AttachmentStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.util.unit.DataSize;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * El validador y el almacenamiento son colaboradores propios sin dependencias externas, asi que
 * se usan de verdad: el almacenamiento escribe en un directorio temporal. Solo se simulan los
 * repositorios, que son los que tocan la base.
 */
@ExtendWith(MockitoExtension.class)
class AttachmentServiceImplTest {

    private static final UUID ASSIGNMENT_ID = UUID.fromString("c41d8a90-6b2e-4f15-8a77-1d0e9c4b7f32");
    private static final UUID ATTACHMENT_ID = UUID.fromString("5e0b3d21-77af-4c69-9d1a-6b8e2f0c4a75");
    private static final byte[] PDF = {0x25, 0x50, 0x44, 0x46, 0x2D, 0x31, 0x2E, 0x37};
    private static final byte[] PNG = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};

    @TempDir
    Path directorio;

    @Mock
    private AssignmentRepository assignmentRepository;

    @Mock
    private AttachmentRepository attachmentRepository;

    private final AttachmentMapper attachmentMapper = new AttachmentMapperImpl();

    private AttachmentService attachmentService;

    @BeforeEach
    void setUp() {
        AttachmentProperties properties =
                new AttachmentProperties(directorio.toString(), DataSize.ofKilobytes(100));

        AttachmentStorage storage = new AttachmentStorage(properties);
        storage.prepareDirectory();

        attachmentService = new AttachmentServiceImpl(assignmentRepository, attachmentRepository,
                attachmentMapper, new AttachmentValidator(properties), storage);
    }

    @Nested
    class Alta {

        @Test
        @DisplayName("Un PDF valido se guarda en disco y se registran sus metadatos")
        void storesPdf() {
            when(assignmentRepository.findById(ASSIGNMENT_ID)).thenReturn(Optional.of(assignment()));
            when(attachmentRepository.save(any(Attachment.class))).thenAnswer(invocation ->
                    persisted(invocation.getArgument(0)));

            AttachmentResponse response = attachmentService.attach(
                    ASSIGNMENT_ID, file("carta-porte.pdf", "application/pdf", PDF));

            assertThat(response.id()).isEqualTo(ATTACHMENT_ID);
            assertThat(response.type()).isEqualTo(AttachmentType.PDF);
            assertThat(response.originalFilename()).isEqualTo("carta-porte.pdf");
            assertThat(response.contentType()).isEqualTo("application/pdf");
            assertThat(response.sizeInBytes()).isEqualTo(PDF.length);
            assertThat(archivosEnDisco()).isEqualTo(1);
        }

        @Test
        void storesImage() {
            when(assignmentRepository.findById(ASSIGNMENT_ID)).thenReturn(Optional.of(assignment()));
            when(attachmentRepository.save(any(Attachment.class))).thenAnswer(invocation ->
                    persisted(invocation.getArgument(0)));

            AttachmentResponse response = attachmentService.attach(
                    ASSIGNMENT_ID, file("evidencia.png", "image/png", PNG));

            assertThat(response.type()).isEqualTo(AttachmentType.IMAGE);
            assertThat(archivosEnDisco()).isEqualTo(1);
        }

        @Test
        @DisplayName("El nombre en disco no es el que envio el cliente")
        void doesNotStoreWithTheClientProvidedName() throws IOException {
            when(assignmentRepository.findById(ASSIGNMENT_ID)).thenReturn(Optional.of(assignment()));
            when(attachmentRepository.save(any(Attachment.class))).thenAnswer(invocation ->
                    persisted(invocation.getArgument(0)));

            attachmentService.attach(ASSIGNMENT_ID, file("carta-porte.pdf", "application/pdf", PDF));

            try (Stream<Path> archivos = Files.list(directorio)) {
                assertThat(archivos).singleElement()
                        .satisfies(path -> assertThat(path.getFileName().toString())
                                .doesNotContain("carta-porte")
                                .endsWith(".pdf"));
            }
        }
    }

    @Nested
    class ArchivosRechazados {

        @Test
        @DisplayName("Un archivo invalido no llega a escribirse")
        void doesNotWriteInvalidFile() {
            when(assignmentRepository.findById(ASSIGNMENT_ID)).thenReturn(Optional.of(assignment()));

            assertThatThrownBy(() -> attachmentService.attach(
                    ASSIGNMENT_ID, file("script.exe", "application/octet-stream", PDF)))
                    .isInstanceOf(InvalidAttachmentException.class);

            assertThat(archivosEnDisco()).isZero();
            verify(attachmentRepository, never()).save(any());
        }

        @Test
        void rejectsFileOverTheConfiguredLimit() {
            when(assignmentRepository.findById(ASSIGNMENT_ID)).thenReturn(Optional.of(assignment()));

            byte[] grande = new byte[(int) DataSize.ofKilobytes(101).toBytes()];
            System.arraycopy(PDF, 0, grande, 0, PDF.length);

            assertThatThrownBy(() -> attachmentService.attach(
                    ASSIGNMENT_ID, file("grande.pdf", "application/pdf", grande)))
                    .isInstanceOf(AttachmentTooLargeException.class);

            assertThat(archivosEnDisco()).isZero();
        }

        @Test
        @DisplayName("Si la asignacion no existe no se valida ni se escribe nada")
        void rejectsUnknownAssignment() {
            when(assignmentRepository.findById(ASSIGNMENT_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> attachmentService.attach(
                    ASSIGNMENT_ID, file("carta-porte.pdf", "application/pdf", PDF)))
                    .isInstanceOf(AssignmentNotFoundException.class);

            assertThat(archivosEnDisco()).isZero();
        }
    }

    @Nested
    class Compensacion {

        @Test
        @DisplayName("Si falla el registro en la base, el archivo ya escrito se descarta")
        void deletesStoredFileWhenPersistenceFails() {
            when(assignmentRepository.findById(ASSIGNMENT_ID)).thenReturn(Optional.of(assignment()));
            when(attachmentRepository.save(any(Attachment.class)))
                    .thenThrow(new DataIntegrityViolationException("fallo al insertar"));

            assertThatThrownBy(() -> attachmentService.attach(
                    ASSIGNMENT_ID, file("carta-porte.pdf", "application/pdf", PDF)))
                    .isInstanceOf(DataIntegrityViolationException.class);

            assertThat(archivosEnDisco())
                    .as("no debe quedar un archivo huerfano en el directorio")
                    .isZero();
        }
    }

    @Nested
    class Listado {

        @Test
        void returnsAttachmentsOfTheAssignment() {
            when(assignmentRepository.existsById(ASSIGNMENT_ID)).thenReturn(true);
            when(attachmentRepository.findByAssignmentIdOrderByCreatedAtAsc(ASSIGNMENT_ID))
                    .thenReturn(List.of(persisted(new Attachment(assignment(), AttachmentType.PDF,
                            "carta-porte.pdf", "generado.pdf", "application/pdf", 2048))));

            List<AttachmentResponse> adjuntos = attachmentService.findByAssignment(ASSIGNMENT_ID);

            assertThat(adjuntos).singleElement()
                    .satisfies(adjunto -> assertThat(adjunto.originalFilename()).isEqualTo("carta-porte.pdf"));
        }

        @Test
        void failsWhenAssignmentDoesNotExist() {
            when(assignmentRepository.existsById(ASSIGNMENT_ID)).thenReturn(false);

            assertThatThrownBy(() -> attachmentService.findByAssignment(ASSIGNMENT_ID))
                    .isInstanceOf(AssignmentNotFoundException.class);
        }
    }

    private long archivosEnDisco() {
        try (Stream<Path> archivos = Files.list(directorio)) {
            return archivos.count();
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static Assignment assignment() {
        Assignment assignment = new Assignment(UUID.randomUUID(), UUID.randomUUID());
        ReflectionTestUtils.setField(assignment, "id", ASSIGNMENT_ID);
        return assignment;
    }

    private static Attachment persisted(Attachment attachment) {
        ReflectionTestUtils.setField(attachment, "id", ATTACHMENT_ID);
        ReflectionTestUtils.setField(attachment, "createdAt", Instant.parse("2026-08-27T15:32:10Z"));
        ReflectionTestUtils.setField(attachment, "updatedAt", Instant.parse("2026-08-27T15:32:10Z"));
        return attachment;
    }

    private static MockMultipartFile file(String filename, String contentType, byte[] content) {
        return new MockMultipartFile("file", filename, contentType, content);
    }
}
