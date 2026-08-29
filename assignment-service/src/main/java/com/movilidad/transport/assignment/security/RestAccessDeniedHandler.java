package com.movilidad.transport.assignment.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.movilidad.transport.assignment.config.CorrelationIdFilter;
import com.movilidad.transport.assignment.exception.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Responde 403 en formato JSON cuando el token es valido pero no tiene los permisos requeridos.
 */
@Component
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    private static final Logger log = LoggerFactory.getLogger(RestAccessDeniedHandler.class);

    private final ObjectMapper objectMapper;

    public RestAccessDeniedHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void handle(HttpServletRequest request,
                       HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {

        log.warn("Acceso denegado a {} {}", request.getMethod(), request.getRequestURI());

        ApiError body = ApiError.of(HttpStatus.FORBIDDEN, "FORBIDDEN",
                "No cuenta con permisos para ejecutar esta operacion",
                request.getRequestURI(), MDC.get(CorrelationIdFilter.MDC_KEY));

        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
