package com.movilidad.transport.assignment.client;

import com.movilidad.transport.assignment.exception.ExternalServiceException;
import com.movilidad.transport.assignment.exception.ExternalServiceUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * Traduccion comun de los fallos de las llamadas remotas.
 * <p>
 * La distincion importante es entre un 404 y todo lo demas: un 404 significa que el recurso no
 * existe, que es informacion util para el negocio y se devuelve como {@code Optional.empty()};
 * cualquier otro fallo es un problema de la integracion y no debe confundirse con un dato.
 */
final class RemoteCalls {

    private static final Logger log = LoggerFactory.getLogger(RemoteCalls.class);

    private RemoteCalls() {
    }

    static <T> Optional<T> findOptional(String service, String resource, Supplier<T> call) {
        try {
            return Optional.ofNullable(call.get());

        } catch (HttpStatusCodeException ex) {
            if (ex.getStatusCode().value() == 404) {
                log.debug("{} no encontrado en {}", resource, service);
                return Optional.empty();
            }
            log.error("{} respondio {} al consultar {}: {}",
                    service, ex.getStatusCode(), resource, ex.getResponseBodyAsString());
            throw new ExternalServiceException(service, ex.getStatusCode().value(), ex);

        } catch (ResourceAccessException ex) {
            // Conexion rechazada, host desconocido o tiempo de espera agotado.
            log.error("No se pudo contactar a {} para consultar {}: {}", service, resource, ex.getMessage());
            throw new ExternalServiceUnavailableException(service, ex);

        } catch (RestClientException ex) {
            // Respuesta ilegible: contrato roto entre servicios.
            log.error("Respuesta invalida de {} al consultar {}", service, resource, ex);
            throw new ExternalServiceException(service, 502, ex);
        }
    }
}
