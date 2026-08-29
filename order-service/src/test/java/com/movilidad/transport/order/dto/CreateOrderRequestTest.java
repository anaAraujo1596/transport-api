package com.movilidad.transport.order.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CreateOrderRequestTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    @Test
    void acceptsValidRequest() {
        var request = new CreateOrderRequest("Av. Insurgentes Sur 1602, CDMX", "Naucalpan, Edo. Mex.");

        assertThat(validator.validate(request)).isEmpty();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   ", "ab"})
    @DisplayName("Origen vacio, en blanco o demasiado corto es invalido")
    void rejectsInvalidOrigin(String origin) {
        var request = new CreateOrderRequest(origin, "Naucalpan, Edo. Mex.");

        Set<ConstraintViolation<CreateOrderRequest>> violations = validator.validate(request);

        assertThat(violations).isNotEmpty()
                .allSatisfy(violation -> assertThat(violation.getPropertyPath()).hasToString("origin"));
    }

    @Test
    void rejectsOriginLongerThanColumn() {
        var request = new CreateOrderRequest("x".repeat(151), "Naucalpan, Edo. Mex.");

        assertThat(validator.validate(request))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("origin");
    }

    @Test
    @DisplayName("Se recortan los espacios sobrantes del origen y el destino")
    void trimsWhitespace() {
        var request = new CreateOrderRequest("  Toluca  ", "  Queretaro ");

        assertThat(request.origin()).isEqualTo("Toluca");
        assertThat(request.destination()).isEqualTo("Queretaro");
    }
}
