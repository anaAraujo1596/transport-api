package com.movilidad.transport.assignment.config;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.HandlerMapping;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Se engancha un appender de Logback al logger del filtro para poder afirmar sobre el evento
 * real, incluidos los campos del MDC: son ellos los que terminan como atributos del JSON.
 */
class RequestLoggingFilterTest {

    private final RequestLoggingFilter filter = new RequestLoggingFilter();
    private final Logger logger = (Logger) LoggerFactory.getLogger(RequestLoggingFilter.class);
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    @BeforeEach
    void setUp() {
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void tearDown() {
        logger.detachAppender(appender);
        appender.stop();
        MDC.clear();
    }

    @Test
    @DisplayName("Se registra una linea con metodo, ruta, estado y duracion")
    void logsMethodPathStatusAndDuration() throws Exception {
        ejecutar(peticion("GET", "/api/assignments"), respuesta(200));

        assertThat(appender.list).singleElement().satisfies(evento -> {
            assertThat(evento.getLevel()).isEqualTo(Level.INFO);

            Map<String, String> mdc = evento.getMDCPropertyMap();
            assertThat(mdc).containsEntry("http.method", "GET")
                    .containsEntry("http.path", "/api/assignments")
                    .containsEntry("http.status", "200");
            assertThat(Long.parseLong(mdc.get("http.duration_ms"))).isNotNegative();
        });
    }

    @Test
    @DisplayName("Se registra el patron del endpoint, no solo la ruta con identificadores")
    void logsTheMatchedRoute() throws Exception {
        MockHttpServletRequest request = peticion("GET", "/api/assignments/3f2a6c58-9c1f-4d3e-8b77-0f5b4a1c9d21");
        request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/api/assignments/{id}");

        ejecutar(request, respuesta(200));

        assertThat(mdcDelPrimerEvento()).containsEntry("http.route", "/api/assignments/{id}");
    }

    @Test
    @DisplayName("Un error de cliente sube el nivel a warn")
    void logsClientErrorAsWarning() throws Exception {
        ejecutar(peticion("GET", "/api/assignments/otro"), respuesta(404));

        assertThat(appender.list).singleElement()
                .satisfies(evento -> assertThat(evento.getLevel()).isEqualTo(Level.WARN));
    }

    @Test
    @DisplayName("Un error del servidor se registra como error")
    void logsServerErrorAsError() throws Exception {
        ejecutar(peticion("POST", "/api/assignments"), respuesta(500));

        assertThat(appender.list).singleElement()
                .satisfies(evento -> assertThat(evento.getLevel()).isEqualTo(Level.ERROR));
    }

    @Test
    @DisplayName("Los filtros de busqueda se conservan porque sirven para reproducir la consulta")
    void keepsHarmlessQueryParameters() throws Exception {
        MockHttpServletRequest request = peticion("GET", "/api/assignments");
        request.setQueryString("status=CREATED&origin=toluca");

        ejecutar(request, respuesta(200));

        assertThat(mdcDelPrimerEvento()).containsEntry("http.query", "status=CREATED&origin=toluca");
    }

    @Test
    @DisplayName("Un token en la URL se enmascara")
    void redactsSensitiveQueryParameters() throws Exception {
        MockHttpServletRequest request = peticion("GET", "/api/assignments");
        request.setQueryString("status=CREATED&access_token=eyJhbGciOiJIUzI1NiJ9.abc&password=secreta");

        ejecutar(request, respuesta(200));

        String query = mdcDelPrimerEvento().get("http.query");
        assertThat(query).isEqualTo("status=CREATED&access_token=***&password=***")
                .doesNotContain("eyJhbGciOiJIUzI1NiJ9")
                .doesNotContain("secreta");
    }

    @Test
    @DisplayName("La cabecera Authorization nunca llega al log")
    void neverLogsTheAuthorizationHeader() throws Exception {
        MockHttpServletRequest request = peticion("GET", "/api/assignments");
        request.addHeader("Authorization", "Bearer eyJhbGciOiJIUzI1NiJ9.token-secreto");

        ejecutar(request, respuesta(200));

        assertThat(appender.list).singleElement().satisfies(evento -> {
            assertThat(evento.getFormattedMessage()).doesNotContain("token-secreto");
            assertThat(evento.getMDCPropertyMap().values()).noneMatch(valor -> valor.contains("token-secreto"));
        });
    }

    @Test
    @DisplayName("Las sondas de salud no se registran: golpean cada pocos segundos")
    void skipsActuatorProbes() throws Exception {
        ejecutar(peticion("GET", "/actuator/health"), respuesta(200));

        assertThat(appender.list).isEmpty();
    }

    @Test
    void skipsSwaggerRequests() throws Exception {
        ejecutar(peticion("GET", "/swagger-ui/index.html"), respuesta(200));

        assertThat(appender.list).isEmpty();
    }

    @Test
    @DisplayName("El MDC queda limpio: los hilos se reutilizan entre peticiones")
    void clearsMdcAfterLogging() throws Exception {
        ejecutar(peticion("GET", "/api/assignments"), respuesta(200));

        assertThat(MDC.get("http.method")).isNull();
        assertThat(MDC.get("http.status")).isNull();
        assertThat(MDC.get("http.duration_ms")).isNull();
    }

    private void ejecutar(MockHttpServletRequest request, MockHttpServletResponse response) throws Exception {
        filter.doFilter(request, response, new MockFilterChain());
    }

    private Map<String, String> mdcDelPrimerEvento() {
        assertThat(appender.list).isNotEmpty();
        return appender.list.get(0).getMDCPropertyMap();
    }

    private static MockHttpServletRequest peticion(String metodo, String uri) {
        return new MockHttpServletRequest(metodo, uri);
    }

    private static MockHttpServletResponse respuesta(int status) {
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setStatus(status);
        return response;
    }
}
