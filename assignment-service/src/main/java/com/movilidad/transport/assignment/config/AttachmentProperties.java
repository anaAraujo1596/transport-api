package com.movilidad.transport.assignment.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

/**
 * Configuracion del almacenamiento de adjuntos.
 * <p>
 * El directorio es un area de paso: los archivos se guardan ahi mientras el servicio los
 * necesita, y en un despliegue real se moverian a un almacenamiento de objetos. En la base
 * solo queda la referencia, nunca el binario.
 */
@Validated
@ConfigurationProperties(prefix = "attachments")
public record AttachmentProperties(

        @NotBlank String storageDirectory,

        DataSize maxFileSize) {

    public AttachmentProperties {
        maxFileSize = maxFileSize == null ? DataSize.ofMegabytes(5) : maxFileSize;
    }
}
