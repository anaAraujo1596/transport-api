package com.movilidad.transport.assignment.service;

import com.movilidad.transport.assignment.config.AttachmentProperties;
import com.movilidad.transport.assignment.entity.AttachmentType;
import com.movilidad.transport.assignment.exception.AttachmentTooLargeException;
import com.movilidad.transport.assignment.exception.InvalidAttachmentException;
import com.movilidad.transport.assignment.service.AttachmentValidator.ValidatedAttachment;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AttachmentValidatorTest {

    private static final byte[] PDF = bytes(0x25, 0x50, 0x44, 0x46, 0x2D, 0x31, 0x2E, 0x37);
    private static final byte[] PNG = bytes(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A);
    private static final byte[] JPEG = bytes(0xFF, 0xD8, 0xFF, 0xE0, 0x00, 0x10, 0x4A, 0x46);

    private final AttachmentValidator validator =
            new AttachmentValidator(new AttachmentProperties("./target/adjuntos", DataSize.ofKilobytes(100)));

    @Nested
    class ArchivosAceptados {

        @Test
        void acceptsPdf() {
            ValidatedAttachment validated = validator.validate(
                    file("carta-porte.pdf", "application/pdf", PDF));

            assertThat(validated.type()).isEqualTo(AttachmentType.PDF);
            assertThat(validated.extension()).isEqualTo("pdf");
            assertThat(validated.contentType()).isEqualTo("application/pdf");
            assertThat(validated.originalFilename()).isEqualTo("carta-porte.pdf");
            assertThat(validated.sizeInBytes()).isEqualTo(PDF.length);
        }

        @Test
        void acceptsPng() {
            assertThat(validator.validate(file("evidencia.png", "image/png", PNG)).type())
                    .isEqualTo(AttachmentType.IMAGE);
        }

        @ParameterizedTest(name = "acepta {0}")
        @CsvSource({"evidencia.jpg", "evidencia.jpeg", "EVIDENCIA.JPG"})
        @DisplayName("Las dos extensiones de JPEG se aceptan, sin importar mayusculas")
        void acceptsBothJpegExtensions(String filename) {
            ValidatedAttachment validated = validator.validate(file(filename, "image/jpeg", JPEG));

            assertThat(validated.type()).isEqualTo(AttachmentType.IMAGE);
            assertThat(validated.extension()).isIn("jpg", "jpeg");
        }

        @Test
        @DisplayName("Se ignoran los parametros del Content-Type")
        void ignoresContentTypeParameters() {
            assertThat(validator.validate(file("carta.pdf", "application/pdf; charset=UTF-8", PDF)).type())
                    .isEqualTo(AttachmentType.PDF);
        }
    }

    @Nested
    class ArchivosRechazados {

        @Test
        void rejectsEmptyFile() {
            assertThatThrownBy(() -> validator.validate(file("vacio.pdf", "application/pdf", new byte[0])))
                    .isInstanceOf(InvalidAttachmentException.class)
                    .hasMessageContaining("vacio");
        }

        @Test
        void rejectsNullFile() {
            assertThatThrownBy(() -> validator.validate(null))
                    .isInstanceOf(InvalidAttachmentException.class);
        }

        @Test
        @DisplayName("Una extension no permitida se rechaza aunque el contenido sea valido")
        void rejectsForbiddenExtension() {
            assertThatThrownBy(() -> validator.validate(file("script.exe", "application/pdf", PDF)))
                    .isInstanceOf(InvalidAttachmentException.class)
                    .hasMessageContaining("no corresponde al tipo de contenido");
        }

        @Test
        void rejectsForbiddenContentType() {
            assertThatThrownBy(() -> validator.validate(
                    file("documento.pdf", "application/octet-stream", PDF)))
                    .isInstanceOf(InvalidAttachmentException.class)
                    .hasMessageContaining("application/octet-stream");
        }

        @Test
        @DisplayName("La extension y el tipo de contenido tienen que corresponderse")
        void rejectsMismatchBetweenExtensionAndContentType() {
            assertThatThrownBy(() -> validator.validate(file("evidencia.png", "application/pdf", PDF)))
                    .isInstanceOf(InvalidAttachmentException.class)
                    .hasMessageContaining("no corresponde");
        }

        @Test
        void rejectsFileWithoutExtension() {
            assertThatThrownBy(() -> validator.validate(file("documento", "application/pdf", PDF)))
                    .isInstanceOf(InvalidAttachmentException.class)
                    .hasMessageContaining("extensiones");
        }

        @Test
        void rejectsFileWithoutName() {
            assertThatThrownBy(() -> validator.validate(file("", "application/pdf", PDF)))
                    .isInstanceOf(InvalidAttachmentException.class)
                    .hasMessageContaining("nombre");
        }

        @Test
        @DisplayName("Un ejecutable renombrado a .pdf no pasa: el contenido no miente")
        void rejectsFileWhoseContentDoesNotMatchItsDeclaredType() {
            byte[] ejecutable = bytes(0x4D, 0x5A, 0x90, 0x00);

            assertThatThrownBy(() -> validator.validate(file("troyano.pdf", "application/pdf", ejecutable)))
                    .isInstanceOf(InvalidAttachmentException.class)
                    .hasMessageContaining("no corresponde a un PDF");
        }

        @Test
        @DisplayName("Una imagen declarada como PNG con bytes de JPEG se rechaza")
        void rejectsImageWithWrongSignature() {
            assertThatThrownBy(() -> validator.validate(file("evidencia.png", "image/png", JPEG)))
                    .isInstanceOf(InvalidAttachmentException.class)
                    .hasMessageContaining("PNG");
        }

        @Test
        @DisplayName("Un archivo mas pequeno que la firma esperada se rechaza")
        void rejectsTruncatedFile() {
            assertThatThrownBy(() -> validator.validate(file("carta.pdf", "application/pdf", bytes(0x25, 0x50))))
                    .isInstanceOf(InvalidAttachmentException.class);
        }

        @Test
        void rejectsFileOverTheConfiguredLimit() {
            byte[] grande = new byte[(int) DataSize.ofKilobytes(101).toBytes()];
            System.arraycopy(PDF, 0, grande, 0, PDF.length);

            assertThatThrownBy(() -> validator.validate(file("grande.pdf", "application/pdf", grande)))
                    .isInstanceOf(AttachmentTooLargeException.class)
                    .hasMessageContaining("maximo permitido");
        }

        @Test
        @DisplayName("El contenido de texto plano no se confunde con un PDF")
        void rejectsPlainTextRenamedAsPdf() {
            byte[] texto = "Esto no es un PDF".getBytes(StandardCharsets.UTF_8);

            assertThatThrownBy(() -> validator.validate(file("nota.pdf", "application/pdf", texto)))
                    .isInstanceOf(InvalidAttachmentException.class);
        }
    }

    @Nested
    class SaneadoDelNombre {

        @Test
        @DisplayName("Un nombre con ruta de Windows se reduce al nombre del archivo")
        void keepsOnlyTheFilenameFromAWindowsPath() {
            ValidatedAttachment validated = validator.validate(
                    file("C:\\Users\\operador\\carta-porte.pdf", "application/pdf", PDF));

            assertThat(validated.originalFilename()).isEqualTo("carta-porte.pdf");
        }

        @Test
        @DisplayName("Un intento de salir del directorio queda neutralizado")
        void neutralizesPathTraversalAttempt() {
            ValidatedAttachment validated = validator.validate(
                    file("../../etc/passwd.pdf", "application/pdf", PDF));

            assertThat(validated.originalFilename()).isEqualTo("passwd.pdf").doesNotContain("..");
        }
    }

    private static MockMultipartFile file(String filename, String contentType, byte[] content) {
        return new MockMultipartFile("file", filename, contentType, content);
    }

    private static byte[] bytes(int... values) {
        byte[] result = new byte[values.length];
        for (int i = 0; i < values.length; i++) {
            result[i] = (byte) values[i];
        }
        return result;
    }
}
