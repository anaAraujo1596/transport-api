package com.movilidad.transport.assignment.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

/**
 * Vista minima de un conductor: identidad y si esta habilitado para recibir asignaciones.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DriverSummary(UUID id, String name, boolean active) {
}
