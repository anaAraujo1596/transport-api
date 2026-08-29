package com.movilidad.transport.auth.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.List;

/**
 * Usuarios de la prueba, definidos en application.yml y cargados en memoria al arrancar.
 * <p>
 * Es deliberadamente lo mas simple que resuelve el requisito. En un entorno real esto se
 * sustituye por un directorio corporativo o un proveedor de identidad, y el unico punto que
 * habria que cambiar es el {@code UserDetailsService}: el resto del servicio no sabe de donde
 * salen los usuarios.
 */
@Validated
@ConfigurationProperties(prefix = "auth")
public record AuthUsersProperties(@NotEmpty @Valid List<UserDefinition> users) {

    public record UserDefinition(

            @NotBlank String username,

            /* Se recibe en claro y se cifra con BCrypt al construir el usuario en memoria. */
            @NotBlank String password,

            @NotEmpty List<String> roles) {
    }
}
