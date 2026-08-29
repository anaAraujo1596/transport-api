package com.movilidad.transport.assignment.client;

import com.movilidad.transport.assignment.client.dto.DriverSummary;
import com.movilidad.transport.assignment.exception.ExternalServiceException;
import com.movilidad.transport.assignment.exception.ExternalServiceUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.net.SocketTimeoutException;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class DriverClientTest {

    private static final UUID DRIVER_ID = UUID.fromString("9b7c1e44-2f30-4a86-9c0d-5b2e8f7a3d10");
    private static final String URL = "http://driver-service.test/api/drivers/" + DRIVER_ID;

    private MockRestServiceServer server;
    private DriverClient driverClient;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://driver-service.test");
        server = MockRestServiceServer.bindTo(builder).build();
        driverClient = new DriverClient(builder.build());
    }

    @Test
    void returnsActiveDriver() {
        server.expect(requestTo(URL)).andRespond(withSuccess("""
                {
                  "id": "%s",
                  "name": "Maria Fernanda Lopez",
                  "licenseNumber": "CDMX-A1234567",
                  "active": true
                }""".formatted(DRIVER_ID), MediaType.APPLICATION_JSON));

        Optional<DriverSummary> conductor = driverClient.findById(DRIVER_ID);

        assertThat(conductor).isPresent().get()
                .satisfies(summary -> {
                    assertThat(summary.id()).isEqualTo(DRIVER_ID);
                    assertThat(summary.active()).isTrue();
                });
        server.verify();
    }

    @Test
    @DisplayName("Un conductor dado de baja se devuelve igual: decidir es tarea del servicio")
    void returnsInactiveDriverAsIs() {
        server.expect(requestTo(URL)).andRespond(withSuccess("""
                {"id": "%s", "name": "Jorge Mena", "licenseNumber": "CDMX-C1112223", "active": false}"""
                .formatted(DRIVER_ID), MediaType.APPLICATION_JSON));

        assertThat(driverClient.findById(DRIVER_ID)).get()
                .satisfies(summary -> assertThat(summary.active()).isFalse());
    }

    @Test
    void returnsEmptyOnNotFound() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThat(driverClient.findById(DRIVER_ID)).isEmpty();
    }

    @Test
    void failsOnRemoteClientError() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.BAD_GATEWAY));

        assertThatThrownBy(() -> driverClient.findById(DRIVER_ID))
                .isInstanceOf(ExternalServiceException.class)
                .hasMessageContaining("driver-service");
    }

    @Test
    @DisplayName("Un tiempo de espera agotado se reporta como servicio no disponible")
    void failsOnTimeout() {
        server.expect(requestTo(URL))
                .andRespond(request -> {
                    throw new SocketTimeoutException("Read timed out");
                });

        assertThatThrownBy(() -> driverClient.findById(DRIVER_ID))
                .isInstanceOf(ExternalServiceUnavailableException.class);
    }
}
