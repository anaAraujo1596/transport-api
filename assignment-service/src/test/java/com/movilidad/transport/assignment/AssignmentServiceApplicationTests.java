package com.movilidad.transport.assignment;

import com.movilidad.transport.assignment.client.DriverClient;
import com.movilidad.transport.assignment.client.OrderClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Arranque del contexto contra una base en memoria. Verifica ademas que los dos RestClient
 * se resuelven sin ambiguedad, que es el error de configuracion mas probable aqui.
 */
@SpringBootTest
@ActiveProfiles("test")
class AssignmentServiceApplicationTests {

    @Autowired
    private SecurityFilterChain securityFilterChain;

    @Autowired
    private OrderClient orderClient;

    @Autowired
    private DriverClient driverClient;

    @Test
    void contextLoads() {
        assertThat(securityFilterChain).isNotNull();
        assertThat(orderClient).isNotNull();
        assertThat(driverClient).isNotNull();
    }
}
