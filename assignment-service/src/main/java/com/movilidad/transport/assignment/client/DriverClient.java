package com.movilidad.transport.assignment.client;

import com.movilidad.transport.assignment.client.dto.DriverSummary;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Optional;
import java.util.UUID;

/**
 * Consulta de conductores contra driver-service.
 */
@Component
public class DriverClient {

    static final String SERVICE = "driver-service";

    private final RestClient restClient;

    public DriverClient(@Qualifier("driverRestClient") RestClient restClient) {
        this.restClient = restClient;
    }

    /**
     * @return el conductor, o vacio si driver-service responde 404
     * @throws com.movilidad.transport.assignment.exception.ExternalServiceException            si responde otro error
     * @throws com.movilidad.transport.assignment.exception.ExternalServiceUnavailableException si no responde
     */
    public Optional<DriverSummary> findById(UUID driverId) {
        return RemoteCalls.findOptional(SERVICE, "conductor " + driverId, () -> restClient.get()
                .uri("/api/drivers/{id}", driverId)
                .retrieve()
                .body(DriverSummary.class));
    }
}
