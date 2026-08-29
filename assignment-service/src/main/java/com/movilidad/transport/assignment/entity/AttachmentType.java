package com.movilidad.transport.assignment.entity;

/**
 * Naturaleza del adjunto. Se deduce del tipo de contenido validado, no lo elige el cliente.
 */
public enum AttachmentType {

    /** Documento PDF, por ejemplo la carta porte. */
    PDF,

    /** Evidencia fotografica en PNG o JPG. */
    IMAGE
}
