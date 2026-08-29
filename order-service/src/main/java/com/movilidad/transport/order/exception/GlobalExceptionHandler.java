package com.movilidad.transport.order.exception;

import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.movilidad.transport.order.config.CorrelationIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Punto unico de traduccion de excepciones a {@link ApiError}.
 * <p>
 * Criterio de niveles de log: lo que es culpa del cliente se registra en warn, porque es
 * ruido esperable; lo que puede ser un defecto del servicio se registra en error con el
 * stacktrace completo. El correlationId viaja en la respuesta para poder cruzar ambos.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // --- Errores de negocio ------------------------------------------------------------

    @ExceptionHandler(OrderNotFoundException.class)
    public ResponseEntity<ApiError> handleOrderNotFound(OrderNotFoundException ex, HttpServletRequest request) {
        log.warn("Orden inexistente en {} {}: {}", request.getMethod(), request.getRequestURI(), ex.getMessage());
        return build(ex.getStatus(), ex.getCode(), ex.getMessage(), request);
    }

    @ExceptionHandler(InvalidStatusTransitionException.class)
    public ResponseEntity<ApiError> handleInvalidStatusTransition(InvalidStatusTransitionException ex,
                                                                  HttpServletRequest request) {
        log.warn("Transicion de estado rechazada en {} {}: {}",
                request.getMethod(), request.getRequestURI(), ex.getMessage());
        return build(ex.getStatus(), ex.getCode(), ex.getMessage(), request);
    }

    /** Resto de excepciones de negocio que no requieren un tratamiento propio. */
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiError> handleApiException(ApiException ex, HttpServletRequest request) {
        log.warn("Regla de negocio [{}] en {} {}: {}",
                ex.getCode(), request.getMethod(), request.getRequestURI(), ex.getMessage());
        return build(ex.getStatus(), ex.getCode(), ex.getMessage(), request);
    }

    // --- Errores de validacion ---------------------------------------------------------

    /** Cuerpo anotado con @Valid que no cumple las restricciones. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleBodyValidation(MethodArgumentNotValidException ex,
                                                         HttpServletRequest request) {
        return validationError(ex.getBindingResult(), "La peticion contiene campos invalidos", request);
    }

    /** Parametros de consulta agrupados en un objeto (por ejemplo los filtros del listado). */
    @ExceptionHandler(BindException.class)
    public ResponseEntity<ApiError> handleBinding(BindException ex, HttpServletRequest request) {
        return validationError(ex.getBindingResult(), "La peticion contiene parametros invalidos", request);
    }

    /** Restricciones declaradas directamente sobre parametros del metodo. */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ApiError> handleMethodValidation(HandlerMethodValidationException ex,
                                                           HttpServletRequest request) {
        List<ApiError.FieldViolation> violations = ex.getAllErrors().stream()
                .map(error -> new ApiError.FieldViolation(null, error.getDefaultMessage(), null))
                .toList();

        return validationError(violations, "La peticion contiene parametros invalidos", request);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiError> handleConstraintViolation(ConstraintViolationException ex,
                                                              HttpServletRequest request) {
        List<ApiError.FieldViolation> violations = ex.getConstraintViolations().stream()
                .map(violation -> new ApiError.FieldViolation(
                        violation.getPropertyPath().toString(),
                        violation.getMessage(),
                        violation.getInvalidValue()))
                .toList();

        return validationError(violations, "La peticion contiene parametros invalidos", request);
    }

    // --- Peticiones mal formadas -------------------------------------------------------

    /**
     * Cubre el UUID mal escrito en la ruta y cualquier otro parametro que no se pueda convertir
     * al tipo esperado.
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleTypeMismatch(MethodArgumentTypeMismatchException ex,
                                                       HttpServletRequest request) {
        Class<?> tipoEsperado = ex.getRequiredType();

        String code = "INVALID_PARAMETER";
        String message = "El parametro '%s' no tiene un formato valido".formatted(ex.getName());

        if (UUID.class.equals(tipoEsperado)) {
            code = "INVALID_UUID";
            message = "El identificador '%s' no es un UUID valido".formatted(ex.getValue());
        } else if (tipoEsperado != null && tipoEsperado.isEnum()) {
            code = "INVALID_ENUM_VALUE";
            message = "El valor '%s' no es valido para '%s'. Valores permitidos: %s"
                    .formatted(ex.getValue(), ex.getName(), enumValues(tipoEsperado));
        }

        log.warn("{} en {} {}", message, request.getMethod(), request.getRequestURI());
        return build(HttpStatus.BAD_REQUEST, code, message, request);
    }

    /**
     * Cuerpo que Jackson no puede leer: JSON roto o un valor que no corresponde al tipo del campo,
     * caso tipico de un estado inexistente en el enum.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadableBody(HttpMessageNotReadableException ex,
                                                         HttpServletRequest request) {
        String code = "MALFORMED_REQUEST";
        String message = "El cuerpo de la peticion no se puede interpretar";

        InvalidFormatException cause = findInvalidFormat(ex);
        if (cause != null && cause.getTargetType() != null) {
            String campo = fieldPath(cause);
            if (cause.getTargetType().isEnum()) {
                code = "INVALID_ENUM_VALUE";
                message = "El valor '%s' no es valido para '%s'. Valores permitidos: %s"
                        .formatted(cause.getValue(), campo, enumValues(cause.getTargetType()));
            } else if (UUID.class.equals(cause.getTargetType())) {
                code = "INVALID_UUID";
                message = "El valor '%s' de '%s' no es un UUID valido".formatted(cause.getValue(), campo);
            }
        }

        log.warn("Cuerpo rechazado en {} {}: {}", request.getMethod(), request.getRequestURI(), message);
        return build(HttpStatus.BAD_REQUEST, code, message, request);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiError> handleMissingParameter(MissingServletRequestParameterException ex,
                                                           HttpServletRequest request) {
        String message = "Falta el parametro obligatorio '%s'".formatted(ex.getParameterName());
        log.warn("{} en {} {}", message, request.getMethod(), request.getRequestURI());
        return build(HttpStatus.BAD_REQUEST, "MISSING_PARAMETER", message, request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiError> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex,
                                                             HttpServletRequest request) {
        return build(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED",
                "El metodo %s no esta soportado en este recurso".formatted(ex.getMethod()), request);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiError> handleMediaTypeNotSupported(HttpMediaTypeNotSupportedException ex,
                                                                HttpServletRequest request) {
        return build(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE",
                "El tipo de contenido %s no esta soportado".formatted(ex.getContentType()), request);
    }

    /** Ruta que no corresponde a ningun endpoint. */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> handleNoResource(NoResourceFoundException ex, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, "ENDPOINT_NOT_FOUND", "El recurso solicitado no existe", request);
    }

    // --- Seguridad y persistencia ------------------------------------------------------

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        log.warn("Acceso denegado a {} {}", request.getMethod(), request.getRequestURI());
        return build(HttpStatus.FORBIDDEN, "FORBIDDEN",
                "No cuenta con permisos para ejecutar esta operacion", request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> handleDataIntegrity(DataIntegrityViolationException ex,
                                                        HttpServletRequest request) {
        log.error("Violacion de integridad en {} {}", request.getMethod(), request.getRequestURI(), ex);
        return build(HttpStatus.CONFLICT, "DATA_INTEGRITY_VIOLATION",
                "La operacion viola una restriccion de datos", request);
    }

    // --- Ultimo recurso ----------------------------------------------------------------

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Error no controlado en {} {}", request.getMethod(), request.getRequestURI(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR",
                "Ocurrio un error inesperado. Reporte el correlationId a soporte para su seguimiento",
                request);
    }

    // --- Utilidades --------------------------------------------------------------------

    private ResponseEntity<ApiError> validationError(BindingResult bindingResult, String message,
                                                     HttpServletRequest request) {
        List<ApiError.FieldViolation> violations = bindingResult.getAllErrors().stream()
                .map(GlobalExceptionHandler::toViolation)
                .toList();

        return validationError(violations, message, request);
    }

    private ResponseEntity<ApiError> validationError(List<ApiError.FieldViolation> violations, String message,
                                                     HttpServletRequest request) {
        log.warn("Validacion fallida en {} {}: {}", request.getMethod(), request.getRequestURI(), violations);

        ApiError body = ApiError.of(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message,
                        request.getRequestURI(), correlationId())
                .withViolations(violations);

        return ResponseEntity.badRequest().body(body);
    }

    private static ApiError.FieldViolation toViolation(ObjectError error) {
        if (error instanceof FieldError fieldError) {
            return new ApiError.FieldViolation(fieldError.getField(), fieldError.getDefaultMessage(),
                    fieldError.getRejectedValue());
        }
        // Validaciones a nivel de objeto, como el rango de fechas del filtro de ordenes.
        return new ApiError.FieldViolation(error.getObjectName(), error.getDefaultMessage(), null);
    }

    /**
     * Jackson puede envolver el fallo de conversion en otras excepciones segun donde ocurra,
     * asi que se recorre la cadena de causas.
     */
    private static InvalidFormatException findInvalidFormat(Throwable throwable) {
        for (Throwable actual = throwable; actual != null; actual = actual.getCause()) {
            if (actual instanceof InvalidFormatException invalidFormat) {
                return invalidFormat;
            }
            if (actual.getCause() == actual) {
                break;
            }
        }
        return null;
    }

    private static String fieldPath(JsonMappingException exception) {
        String path = exception.getPath().stream()
                .map(JsonMappingException.Reference::getFieldName)
                .filter(Objects::nonNull)
                .collect(Collectors.joining("."));

        return path.isEmpty() ? "cuerpo de la peticion" : path;
    }

    private static String enumValues(Class<?> enumType) {
        return Arrays.stream(enumType.getEnumConstants())
                .map(String::valueOf)
                .collect(Collectors.joining(", "));
    }

    private ResponseEntity<ApiError> build(HttpStatus status, String code, String message,
                                           HttpServletRequest request) {
        return ResponseEntity.status(status)
                .body(ApiError.of(status, code, message, request.getRequestURI(), correlationId()));
    }

    private String correlationId() {
        return MDC.get(CorrelationIdFilter.MDC_KEY);
    }
}
