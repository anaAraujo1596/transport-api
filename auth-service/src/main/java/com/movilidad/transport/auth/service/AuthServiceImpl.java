package com.movilidad.transport.auth.service;

import com.movilidad.transport.auth.dto.LoginRequest;
import com.movilidad.transport.auth.dto.LoginResponse;
import com.movilidad.transport.auth.exception.InvalidCredentialsException;
import com.movilidad.transport.auth.security.JwtService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
public class AuthServiceImpl implements AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);
    private static final String ROLE_PREFIX = "ROLE_";

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthServiceImpl(AuthenticationManager authenticationManager, JwtService jwtService) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    /**
     * La verificacion la hace el AuthenticationManager de Spring Security, no este servicio:
     * comparar contrasenas a mano es justo el tipo de codigo que conviene no escribir.
     * <p>
     * Todas las causas de fallo se convierten en la misma excepcion. Distinguir entre usuario
     * inexistente, cuenta bloqueada y contrasena incorrecta le confirma a quien esta probando
     * cuales usuarios existen.
     */
    @Override
    public LoginResponse login(LoginRequest request) {
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.username(), request.password()));
        } catch (AuthenticationException ex) {
            throw new InvalidCredentialsException();
        }

        List<String> roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .map(AuthServiceImpl::withoutRolePrefix)
                .toList();

        String username = authentication.getName();
        String token = jwtService.generateToken(username, roles);
        Duration expiration = jwtService.expiration();

        log.info("Token emitido para {} con roles {} y vigencia de {} minutos",
                username, roles, expiration.toMinutes());

        return new LoginResponse(token, "Bearer", expiration.toSeconds(),
                Instant.now().plus(expiration), username, roles);
    }

    /**
     * Los roles viajan en el token sin el prefijo ROLE_, que es una convencion interna de
     * Spring Security y no parte del contrato entre servicios.
     */
    private static String withoutRolePrefix(String authority) {
        return authority.startsWith(ROLE_PREFIX) ? authority.substring(ROLE_PREFIX.length()) : authority;
    }
}
