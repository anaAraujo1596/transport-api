package com.movilidad.transport.assignment.storage;

import com.movilidad.transport.assignment.config.AttachmentProperties;
import com.movilidad.transport.assignment.exception.AttachmentStorageException;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

/**
 * Escritura de los adjuntos en el directorio configurado.
 * <p>
 * El archivo se guarda con un nombre generado y no con el que trae el cliente: dos usuarios
 * pueden subir "evidencia.jpg" el mismo dia, y un nombre controlado por quien sube el archivo
 * es la puerta de entrada clasica para escribir donde no se debe. El nombre original queda en
 * la base solo para mostrarlo.
 */
@Component
public class AttachmentStorage {

    private static final Logger log = LoggerFactory.getLogger(AttachmentStorage.class);

    private final Path directory;

    public AttachmentStorage(AttachmentProperties properties) {
        this.directory = Paths.get(properties.storageDirectory()).toAbsolutePath().normalize();
    }

    @PostConstruct
    public void prepareDirectory() {
        try {
            Files.createDirectories(directory);
            log.info("Directorio de adjuntos listo en {}", directory);
        } catch (IOException ex) {
            throw new IllegalStateException(
                    "No se pudo preparar el directorio de adjuntos %s".formatted(directory), ex);
        }
    }

    /**
     * @return el nombre generado con el que quedo almacenado el archivo
     */
    public String store(MultipartFile file, String extension) {
        String storedFilename = "%s.%s".formatted(UUID.randomUUID(), extension);
        Path target = resolveInsideDirectory(storedFilename);

        try (InputStream input = file.getInputStream()) {
            Files.copy(input, target);
        } catch (IOException ex) {
            throw new AttachmentStorageException(
                    "No se pudo almacenar el archivo %s".formatted(storedFilename), ex);
        }

        log.debug("Adjunto almacenado en {} ({} bytes)", target, file.getSize());
        return storedFilename;
    }

    /**
     * Borra un archivo ya almacenado. Se usa para no dejar huerfanos cuando el registro de sus
     * metadatos falla despues de haberlo escrito.
     */
    public void delete(String storedFilename) {
        try {
            Files.deleteIfExists(resolveInsideDirectory(storedFilename));
        } catch (IOException ex) {
            // No se propaga: quien llama ya esta atendiendo un fallo previo y este archivo
            // huerfano no debe tapar la causa original.
            log.warn("No se pudo borrar el adjunto {}: {}", storedFilename, ex.getMessage());
        }
    }

    public Path locate(String storedFilename) {
        return resolveInsideDirectory(storedFilename);
    }

    /**
     * Ultima linea de defensa contra un nombre que intente salirse del directorio.
     */
    private Path resolveInsideDirectory(String filename) {
        Path resolved = directory.resolve(filename).normalize();
        if (!resolved.startsWith(directory)) {
            throw new AttachmentStorageException(
                    "La ruta del adjunto queda fuera del directorio configurado", null);
        }
        return resolved;
    }
}
