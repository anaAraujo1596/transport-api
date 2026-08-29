package com.movilidad.transport.assignment.storage;

import com.movilidad.transport.assignment.config.AttachmentProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class AttachmentStorageTest {

    @TempDir
    Path directorio;

    private AttachmentStorage storage;

    @BeforeEach
    void setUp() {
        storage = new AttachmentStorage(
                new AttachmentProperties(directorio.toString(), DataSize.ofMegabytes(5)));
        storage.prepareDirectory();
    }

    @Test
    @DisplayName("El archivo se escribe con su contenido intacto")
    void writesFileContent() throws IOException {
        byte[] contenido = "%PDF-1.7 contenido".getBytes();

        String almacenado = storage.store(file("carta-porte.pdf", contenido), "pdf");

        Path enDisco = directorio.resolve(almacenado);
        assertThat(enDisco).exists();
        assertThat(Files.readAllBytes(enDisco)).isEqualTo(contenido);
    }

    @Test
    @DisplayName("El nombre almacenado es generado, no el que envio el cliente")
    void generatesItsOwnFilename() {
        String almacenado = storage.store(file("carta-porte.pdf", "%PDF".getBytes()), "pdf");

        assertThat(almacenado).doesNotContain("carta-porte").endsWith(".pdf");
    }

    @Test
    @DisplayName("Dos archivos con el mismo nombre no se pisan")
    void doesNotOverwriteFilesWithTheSameOriginalName() {
        String primero = storage.store(file("evidencia.jpg", "uno".getBytes()), "jpg");
        String segundo = storage.store(file("evidencia.jpg", "dos".getBytes()), "jpg");

        assertThat(primero).isNotEqualTo(segundo);
        assertThat(directorio.resolve(primero)).exists();
        assertThat(directorio.resolve(segundo)).exists();
    }

    @Test
    void deletesStoredFile() {
        String almacenado = storage.store(file("carta.pdf", "%PDF".getBytes()), "pdf");

        storage.delete(almacenado);

        assertThat(directorio.resolve(almacenado)).doesNotExist();
    }

    @Test
    @DisplayName("Borrar un archivo inexistente no falla: el borrado es una compensacion, no una operacion critica")
    void deletingAMissingFileIsHarmless() {
        storage.delete("no-existe.pdf");

        assertThat(directorio).exists();
    }

    @Test
    @DisplayName("El directorio se crea si no existe")
    void createsTheDirectoryOnStartup() {
        Path anidado = directorio.resolve("nivel/adjuntos");
        AttachmentStorage nuevo = new AttachmentStorage(
                new AttachmentProperties(anidado.toString(), DataSize.ofMegabytes(5)));

        nuevo.prepareDirectory();

        assertThat(anidado).exists().isDirectory();
    }

    @Test
    void locatesStoredFileInsideTheConfiguredDirectory() {
        String almacenado = storage.store(file("carta.pdf", "%PDF".getBytes()), "pdf");

        assertThat(storage.locate(almacenado)).exists().hasParent(directorio.toAbsolutePath().normalize());
    }

    private static MockMultipartFile file(String filename, byte[] content) {
        return new MockMultipartFile("file", filename, "application/octet-stream", content);
    }
}
