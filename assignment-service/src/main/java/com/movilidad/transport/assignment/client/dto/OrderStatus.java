package com.movilidad.transport.assignment.client.dto;

/**
 * Copia local del ciclo de vida que publica order-service.
 * <p>
 * Se duplica a proposito: los microservicios no comparten un artefacto de dominio comun, de
 * modo que cada uno puede evolucionar sin arrastrar al resto. Lo unico que este servicio
 * necesita saber es si la orden sigue en CREATED.
 */
public enum OrderStatus {

    CREATED,
    IN_TRANSIT,
    DELIVERED,
    CANCELLED
}
