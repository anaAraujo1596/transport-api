package com.movilidad.transport.auth.exception;

import org.springframework.http.HttpStatus;

/**
 * Credenciales que no corresponden a ningun usuario habilitado.
 * <p>
 * El mensaje es deliberadamente ambiguo y el mismo en todos los casos: distinguir entre
 * "el usuario no existe" y "la contrasena es incorrecta" le confirma a quien prueba usuarios
 * cuales de ellos son validos.
 */
public class InvalidCredentialsException extends ApiException {

    public InvalidCredentialsException() {
        super(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Usuario o contrasena incorrectos");
    }
}
