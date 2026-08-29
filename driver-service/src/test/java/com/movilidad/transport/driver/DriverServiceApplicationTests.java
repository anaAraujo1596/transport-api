package com.movilidad.transport.driver;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Arranque del contexto contra una base en memoria, para detectar errores de configuracion
 * sin depender de MySQL.
 */
@SpringBootTest
@ActiveProfiles("test")
class DriverServiceApplicationTests {

    @Autowired
    private SecurityFilterChain securityFilterChain;

    @Test
    void contextLoads() {
        assertThat(securityFilterChain).isNotNull();
    }
}
