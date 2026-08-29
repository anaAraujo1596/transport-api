package com.movilidad.transport.auth.service;

import com.movilidad.transport.auth.dto.LoginRequest;
import com.movilidad.transport.auth.dto.LoginResponse;
import com.movilidad.transport.auth.exception.InvalidCredentialsException;

public interface AuthService {

    /**
     * Verifica las credenciales y emite un token de acceso.
     *
     * @throws InvalidCredentialsException si el usuario no existe, esta deshabilitado o la
     *                                     contrasena no coincide
     */
    LoginResponse login(LoginRequest request);
}
