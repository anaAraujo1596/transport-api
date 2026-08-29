package com.movilidad.transport.auth.controller;

import com.movilidad.transport.auth.dto.AuthenticatedUserResponse;
import com.movilidad.transport.auth.dto.LoginRequest;
import com.movilidad.transport.auth.dto.LoginResponse;
import com.movilidad.transport.auth.exception.ApiError;
import com.movilidad.transport.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@Tag(name = "Autenticacion", description = "Emision y verificacion de tokens de acceso")
public class AuthController {

    private static final String ROLE_PREFIX = "ROLE_";

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping(value = "/auth/login",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @SecurityRequirements   // endpoint publico: no exige el bearer declarado globalmente
    @Operation(summary = "Iniciar sesion",
            description = """
                    Verifica las credenciales y devuelve un token JWT. El token se envia en la
                    cabecera 'Authorization: Bearer <token>' al resto de servicios de la API.""")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Token emitido"),
            @ApiResponse(responseCode = "400", description = "Usuario o contrasena ausentes",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "Credenciales incorrectas",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping(value = "/api/auth/me", produces = MediaType.APPLICATION_JSON_VALUE)
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Consultar el usuario del token",
            description = """
                    Devuelve la identidad que el servicio reconoce en el token recibido. Sirve para
                    comprobar que un token sigue vigente y con que roles. Al estar bajo /api/**, la
                    peticion no llega al controlador si el token falta o no es valido.""")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Token vigente"),
            @ApiResponse(responseCode = "401", description = "Token ausente, vencido o invalido",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public AuthenticatedUserResponse me(Authentication authentication) {
        List<String> roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .map(authority -> authority.startsWith(ROLE_PREFIX)
                        ? authority.substring(ROLE_PREFIX.length())
                        : authority)
                .toList();

        return new AuthenticatedUserResponse(authentication.getName(), roles);
    }
}
