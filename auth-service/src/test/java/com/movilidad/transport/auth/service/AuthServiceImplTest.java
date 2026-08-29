package com.movilidad.transport.auth.service;

import com.movilidad.transport.auth.dto.LoginRequest;
import com.movilidad.transport.auth.dto.LoginResponse;
import com.movilidad.transport.auth.exception.InvalidCredentialsException;
import com.movilidad.transport.auth.security.JwtProperties;
import com.movilidad.transport.auth.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * El AuthenticationManager se simula porque es la pieza de Spring Security que ya esta probada;
 * lo que interesa aqui es que el servicio traduzca bien su resultado. El JwtService es real:
 * asi se comprueba que el token emitido de verdad contiene lo que la respuesta promete.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final Duration VIGENCIA = Duration.ofMinutes(30);

    @Mock
    private AuthenticationManager authenticationManager;

    private final JwtService jwtService = new JwtService(new JwtProperties(
            "clave-solo-para-pruebas-auth-service-0123456789ab", "transport-api-test", VIGENCIA));

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthServiceImpl(authenticationManager, jwtService);
    }

    @Test
    @DisplayName("Un login correcto devuelve un token que contiene al usuario y sus roles")
    void issuesTokenOnValidCredentials() {
        when(authenticationManager.authenticate(any())).thenReturn(autenticado("operador", "ROLE_OPERADOR"));

        LoginResponse response = authService.login(new LoginRequest("operador", "operador123"));

        assertThat(response.username()).isEqualTo("operador");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(VIGENCIA.toSeconds());
        assertThat(response.expiresAt()).isAfter(Instant.now());
        assertThat(response.roles()).containsExactly("OPERADOR");

        assertThat(jwtService.parse(response.accessToken()).getSubject()).isEqualTo("operador");
        assertThat(jwtService.extractRoles(jwtService.parse(response.accessToken())))
                .containsExactly("OPERADOR");
    }

    @Test
    @DisplayName("El prefijo ROLE_ de Spring Security no sale al token ni a la respuesta")
    void stripsSpringRolePrefix() {
        when(authenticationManager.authenticate(any()))
                .thenReturn(autenticado("admin", "ROLE_ADMIN", "ROLE_OPERADOR"));

        LoginResponse response = authService.login(new LoginRequest("admin", "admin123"));

        assertThat(response.roles()).containsExactly("ADMIN", "OPERADOR");
        assertThat(response.accessToken()).isNotBlank();
    }

    @Test
    @DisplayName("Las credenciales se delegan tal cual al AuthenticationManager")
    void delegatesCredentialsToTheAuthenticationManager() {
        when(authenticationManager.authenticate(any())).thenReturn(autenticado("operador", "ROLE_OPERADOR"));

        authService.login(new LoginRequest("operador", "operador123"));

        ArgumentCaptor<Authentication> captor = ArgumentCaptor.forClass(Authentication.class);
        verify(authenticationManager).authenticate(captor.capture());
        assertThat(captor.getValue().getName()).isEqualTo("operador");
        assertThat(captor.getValue().getCredentials()).isEqualTo("operador123");
    }

    @Test
    void rejectsWrongPassword() {
        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThatThrownBy(() -> authService.login(new LoginRequest("operador", "equivocada")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    @DisplayName("Un usuario inexistente produce el mismo error que una contrasena incorrecta")
    void rejectsUnknownUserWithTheSameError() {
        when(authenticationManager.authenticate(any()))
                .thenThrow(new UsernameNotFoundException("No existe"));

        assertThatThrownBy(() -> authService.login(new LoginRequest("fantasma", "loquesea")))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Usuario o contrasena incorrectos");
    }

    @Test
    @DisplayName("Una cuenta deshabilitada tampoco revela su situacion")
    void rejectsDisabledAccountWithTheSameError() {
        when(authenticationManager.authenticate(any()))
                .thenThrow(new DisabledException("Cuenta deshabilitada"));

        assertThatThrownBy(() -> authService.login(new LoginRequest("baja", "loquesea")))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Usuario o contrasena incorrectos");
    }

    private static Authentication autenticado(String username, String... authorities) {
        return new UsernamePasswordAuthenticationToken(username, null,
                List.of(authorities).stream().map(SimpleGrantedAuthority::new).toList());
    }
}
