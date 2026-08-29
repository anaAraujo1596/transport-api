package com.movilidad.transport.assignment.client;

import com.movilidad.transport.assignment.config.CorrelationIdFilter;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.io.IOException;

/**
 * Reenvia a los servicios remotos el contexto de la peticion que estamos atendiendo: el token
 * de quien llama y el identificador de correlacion.
 * <p>
 * Se propaga el token del usuario en lugar de usar credenciales propias del servicio para que
 * order-service y driver-service apliquen los permisos de quien realmente pide la asignacion.
 */
public class ForwardCallerContextInterceptor implements ClientHttpRequestInterceptor {

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body,
                                        ClientHttpRequestExecution execution) throws IOException {

        HttpHeaders headers = request.getHeaders();

        if (headers.getFirst(HttpHeaders.AUTHORIZATION) == null) {
            String authorization = currentRequestHeader(HttpHeaders.AUTHORIZATION);
            if (StringUtils.hasText(authorization)) {
                headers.set(HttpHeaders.AUTHORIZATION, authorization);
            }
        }

        String correlationId = MDC.get(CorrelationIdFilter.MDC_KEY);
        if (StringUtils.hasText(correlationId)) {
            headers.set(CorrelationIdFilter.HEADER, correlationId);
        }

        return execution.execute(request, body);
    }

    private String currentRequestHeader(String name) {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            return attributes.getRequest().getHeader(name);
        }
        return null;
    }
}
