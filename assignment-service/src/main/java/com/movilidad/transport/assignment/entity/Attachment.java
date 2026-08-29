package com.movilidad.transport.assignment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.proxy.HibernateProxy;
import org.hibernate.type.SqlTypes;

import java.util.UUID;

/**
 * Metadatos de un archivo adjunto a una asignacion.
 * <p>
 * El binario nunca entra a la base: aqui solo se guarda el nombre con el que quedo almacenado
 * en disco y los datos necesarios para identificarlo. Una tabla con blobs crece sin control,
 * encarece los respaldos y obliga a leer el archivo entero para cualquier consulta.
 */
@Entity
@Getter
@Table(name = "attachments", indexes = @Index(name = "idx_attachments_assignment_id", columnList = "assignment_id"))
public class Attachment extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "id", columnDefinition = "char(36)", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assignment_id", nullable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_attachments_assignment"))
    private Assignment assignment;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 10)
    private AttachmentType type;

    /** Nombre con el que el usuario subio el archivo, ya saneado. Solo sirve para mostrarlo. */
    @Column(name = "original_filename", nullable = false, length = 255)
    private String originalFilename;

    /** Nombre generado con el que quedo en disco; es el que se usa para recuperarlo. */
    @Column(name = "stored_filename", nullable = false, length = 100)
    private String storedFilename;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Column(name = "size_in_bytes", nullable = false)
    private long sizeInBytes;

    protected Attachment() {
        // requerido por JPA
    }

    public Attachment(Assignment assignment, AttachmentType type, String originalFilename,
                      String storedFilename, String contentType, long sizeInBytes) {
        this.assignment = assignment;
        this.type = type;
        this.originalFilename = originalFilename;
        this.storedFilename = storedFilename;
        this.contentType = contentType;
        this.sizeInBytes = sizeInBytes;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Attachment that)) {
            return false;
        }
        return id != null && id.equals(unwrapId(that));
    }

    @Override
    public int hashCode() {
        return Attachment.class.hashCode();
    }

    @Override
    public String toString() {
        return "Attachment{id=%s, type=%s, storedFilename='%s', sizeInBytes=%d}"
                .formatted(id, type, storedFilename, sizeInBytes);
    }

    private static UUID unwrapId(Attachment attachment) {
        return attachment instanceof HibernateProxy proxy
                ? (UUID) proxy.getHibernateLazyInitializer().getIdentifier()
                : attachment.id;
    }
}
