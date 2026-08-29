package com.movilidad.transport.assignment.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

import java.io.IOException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Registra una linea por peticion atendida, con los datos que se necesitan para diagnosticar
 * sin abrir el codigo: metodo, ruta, endpoint, estado, duracion y quien la hizo.
 * <p>
 * Los campos se publican en el MDC antes de escribir, de modo que en el log JSON aparecen como
 * atributos propios y no embebidos en el texto del mensaje: asi se puede filtrar por estado o
 * agregar por duracion sin tener que analizar cadenas.
 * <p>
 * Se escribe una sola linea, al terminar. Registrar tambien el inicio duplicaria el volumen sin
 * agregar nada: lo que interesa de una peticion se conoce cuando termina.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RequestLoggingFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);

    /**
     * Parametros cuyo valor nunca se escribe. Un token o una contrasena no deberian viajar en la
     * URL, pero si alguien lo hace el log no es el lugar donde deben quedar guardados.
     */
    private static final Set<String> SENSITIVE_PARAMETERS = Set.of(
            "token", "access_token", "refresh_token", "password", "secret", "apikey", "api_key",
            "authorization", "clave", "contrasena");

    private static final String REDACTED = "***";

    /** Umbral a partir del cual una peticion se considera lenta y sube de nivel de log. */
    private static final long SLOW_REQUEST_MILLIS = 2_000;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        long inicio = System.nanoTime();
        try {
            filterChain.doFilter(request, response);
        } finally {
            long duracionMs = (System.nanoTime() - inicio) / 1_000_000;
            registrar(request, response, duracionMs);
        }
    }

    /**
     * Las sondas de salud golpean el servicio cada pocos segundos; registrarlas solo entierra
     * las peticiones reales.
     */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return uri.startsWith("/actuator")
                || uri.startsWith("/swagger-ui")
                || uri.startsWith("/v3/api-docs");
    }

    private void registrar(HttpServletRequest request, HttpServletResponse response, long duracionMs) {
        int status = response.getStatus();

        MDC.put("http.method", request.getMethod());
        MDC.put("http.path", request.getRequestURI());
        MDC.put("http.status", String.valueOf(status));
        MDC.put("http.duration_ms", String.valueOf(duracionMs));

        String endpoint = endpointOf(request);
        if (endpoint != null) {
            MDC.put("http.route", endpoint);
        }

        String query = sanitizedQuery(request.getQueryString());
        if (query != null) {
            MDC.put("http.query", query);
        }

        String usuario = currentUsername();
        if (usuario != null) {
            MDC.put("user.name", usuario);
        }

        try {
            String mensaje = "{} {} -> {} en {} ms";
            Object[] datos = {request.getMethod(), request.getRequestURI(), status, duracionMs};

            if (status >= 500) {
                log.error(mensaje, datos);
            } else if (status >= 400 || duracionMs >= SLOW_REQUEST_MILLIS) {
                log.warn(mensaje, datos);
            } else {
                log.info(mensaje, datos);
            }
        } finally {
            MDC.remove("http.method");
            MDC.remove("http.path");
            MDC.remove("http.status");
            MDC.remove("http.duration_ms");
            MDC.remove("http.route");
            MDC.remove("http.query");
            MDC.remove("user.name");
        }
    }

    /**
     * Patron del endpoint que atendio la peticion, por ejemplo /api/orders/{id}. Es lo que
     * permite agrupar: la ruta concreta lleva identificadores y cada peticion seria distinta.
     */
    private String endpointOf(HttpServletRequest request) {
        Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        return pattern != null ? pattern.toString() : null;
    }

    private String currentUsername() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.isAuthenticated()
                ? authentication.getName()
                : null;
    }

    /**
     * Conserva los parametros de busqueda, que son utiles para reproducir una consulta, pero
     * sustituye el valor de los que puedan llevar una credencial.
     */
    private String sanitizedQuery(String queryString) {
        if (!StringUtils.hasText(queryString)) {
            return null;
        }

        return Arrays.stream(queryString.split("&"))
                .map(RequestLoggingFilter::sanitizedParameter)
                .collect(Collectors.joining("&"));
    }

    private static String sanitizedParameter(String parameter) {
        int separator = parameter.indexOf('=');
        if (separator < 0) {
            return parameter;
        }

        String name = parameter.substring(0, separator);
        return SENSITIVE_PARAMETERS.contains(name.toLowerCase(Locale.ROOT))
                ? name + "=" + REDACTED
                : parameter;
    }
}
