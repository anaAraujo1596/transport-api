package com.movilidad.transport.assignment.service;

import com.movilidad.transport.assignment.config.AttachmentProperties;
import com.movilidad.transport.assignment.entity.AttachmentType;
import com.movilidad.transport.assignment.exception.AttachmentTooLargeException;
import com.movilidad.transport.assignment.exception.InvalidAttachmentException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Reglas de aceptacion de un adjunto.
 * <p>
 * Se comprueban tres cosas y en este orden: el nombre del archivo, lo que el cliente declara y
 * lo que el archivo realmente contiene. La ultima existe porque el nombre y el Content-Type los
 * escribe quien sube el archivo: renombrar un ejecutable a .pdf y declararlo application/pdf es
 * trivial. Los primeros bytes, en cambio, los pone el formato.
 */
@Component
public class AttachmentValidator {

    /**
     * Formatos aceptados. Cada uno amarra tipo de contenido, extensiones y firma binaria, para
     * que los tres tengan que coincidir entre si.
     */
    private enum Format {

        PDF("application/pdf", Set.of("pdf"), AttachmentType.PDF,
                new byte[]{0x25, 0x50, 0x44, 0x46}),                       // %PDF

        PNG("image/png", Set.of("png"), AttachmentType.IMAGE,
                new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47}),                // .PNG

        JPEG("image/jpeg", Set.of("jpg", "jpeg"), AttachmentType.IMAGE,
                new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF});        // SOI de JPEG

        private final String contentType;
        private final Set<String> extensions;
        private final AttachmentType attachmentType;
        private final byte[] signature;

        Format(String contentType, Set<String> extensions, AttachmentType attachmentType, byte[] signature) {
            this.contentType = contentType;
            this.extensions = extensions;
            this.attachmentType = attachmentType;
            this.signature = signature;
        }

        static Format byContentType(String contentType) {
            return Arrays.stream(values())
                    .filter(format -> format.contentType.equals(contentType))
                    .findFirst()
                    .orElse(null);
        }

        static String allowedContentTypes() {
            return Arrays.stream(values()).map(format -> format.contentType).collect(Collectors.joining(", "));
        }

        static String allowedExtensions() {
            return Arrays.stream(values())
                    .flatMap(format -> format.extensions.stream())
                    .map("."::concat)
                    .collect(Collectors.joining(", "));
        }
    }

    /**
     * Datos ya verificados del archivo, listos para almacenar.
     */
    public record ValidatedAttachment(AttachmentType type, String contentType, String extension,
                                      String originalFilename, long sizeInBytes) {
    }

    private final AttachmentProperties properties;

    public AttachmentValidator(AttachmentProperties properties) {
        this.properties = properties;
    }

    public ValidatedAttachment validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidAttachmentException("El archivo esta vacio o no se envio");
        }

        long maxInBytes = properties.maxFileSize().toBytes();
        if (file.getSize() > maxInBytes) {
            throw new AttachmentTooLargeException(file.getSize(), maxInBytes);
        }

        String originalFilename = sanitizedFilename(file);
        String extension = extensionOf(originalFilename);
        String contentType = normalizedContentType(file);

        Format format = Format.byContentType(contentType);
        if (format == null) {
            throw new InvalidAttachmentException(
                    "El tipo de contenido '%s' no esta permitido. Se aceptan: %s"
                            .formatted(contentType, Format.allowedContentTypes()));
        }

        if (!format.extensions.contains(extension)) {
            throw new InvalidAttachmentException(
                    "La extension '.%s' no corresponde al tipo de contenido '%s'"
                            .formatted(extension, contentType));
        }

        if (!hasExpectedSignature(file, format)) {
            throw new InvalidAttachmentException(
                    "El contenido del archivo no corresponde a un %s valido".formatted(format.name()));
        }

        return new ValidatedAttachment(format.attachmentType, contentType, extension,
                originalFilename, file.getSize());
    }

    /**
     * Se queda solo con el nombre del archivo. Algunos clientes envian la ruta completa del disco
     * del usuario, y otros la envian a proposito para intentar escribir fuera del directorio de
     * adjuntos; en ambos casos todo lo que este antes del ultimo separador sobra.
     */
    private String sanitizedFilename(MultipartFile file) {
        String raw = file.getOriginalFilename();
        if (!StringUtils.hasText(raw)) {
            throw new InvalidAttachmentException("El nombre del archivo no es valido");
        }

        // Se normalizan los separadores de Windows antes de limpiar la ruta.
        String filename = StringUtils.getFilename(StringUtils.cleanPath(raw.replace('\\', '/')));

        if (!StringUtils.hasText(filename) || filename.contains("..")) {
            throw new InvalidAttachmentException("El nombre del archivo no es valido");
        }
        if (filename.length() > 255) {
            throw new InvalidAttachmentException("El nombre del archivo excede los 255 caracteres");
        }
        return filename;
    }

    private String extensionOf(String filename) {
        String extension = StringUtils.getFilenameExtension(filename);
        if (!StringUtils.hasText(extension)) {
            throw new InvalidAttachmentException(
                    "El archivo debe tener una de estas extensiones: %s".formatted(Format.allowedExtensions()));
        }
        return extension.toLowerCase(Locale.ROOT);
    }

    private String normalizedContentType(MultipartFile file) {
        String contentType = file.getContentType();
        if (!StringUtils.hasText(contentType)) {
            throw new InvalidAttachmentException("La peticion no declara el tipo de contenido del archivo");
        }
        // Descarta parametros como "; charset=UTF-8" y unifica mayusculas.
        int parametersAt = contentType.indexOf(';');
        if (parametersAt > 0) {
            contentType = contentType.substring(0, parametersAt);
        }
        return contentType.trim().toLowerCase(Locale.ROOT);
    }

    private boolean hasExpectedSignature(MultipartFile file, Format format) {
        byte[] header = new byte[format.signature.length];

        try (InputStream input = file.getInputStream()) {
            int read = input.readNBytes(header, 0, header.length);
            if (read < header.length) {
                return false;
            }
        } catch (IOException ex) {
            throw new InvalidAttachmentException("No se pudo leer el contenido del archivo");
        }

        return Arrays.equals(header, format.signature);
    }
}
