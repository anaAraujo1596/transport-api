package com.movilidad.transport.assignment.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Direcciones y tiempos de espera de los servicios de los que depende la asignacion.
 * <p>
 * Los tiempos son deliberadamente cortos: una asignacion encadena dos llamadas remotas y un
 * cliente colgado es peor que un error rapido.
 */
@Validated
@ConfigurationProperties(prefix = "clients")
public record ExternalServicesProperties(

        @Valid Endpoint order,

        @Valid Endpoint driver,

        Duration connectTimeout,

        Duration readTimeout) {

    public record Endpoint(@NotBlank String baseUrl) {
    }

    public ExternalServicesProperties {
        connectTimeout = connectTimeout == null ? Duration.ofSeconds(2) : connectTimeout;
        readTimeout = readTimeout == null ? Duration.ofSeconds(5) : readTimeout;
    }
}
