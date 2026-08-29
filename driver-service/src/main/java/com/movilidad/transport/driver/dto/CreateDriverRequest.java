package com.movilidad.transport.driver.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Locale;

/**
 * Datos necesarios para dar de alta un conductor. El indicador de actividad no se recibe:
 * todo conductor se registra activo.
 */
@Schema(name = "CreateDriverRequest", description = "Alta de un conductor")
public record CreateDriverRequest(

        @Schema(description = "Nombre completo del conductor", example = "Maria Fernanda Lopez Rios")
        @NotBlank(message = "El nombre es obligatorio")
        @Size(min = 3, max = 120, message = "El nombre debe tener entre {min} y {max} caracteres")
        String name,

        @Schema(description = "Numero de licencia, unico en el sistema", example = "CDMX-A1234567")
        @NotBlank(message = "El numero de licencia es obligatorio")
        @Size(min = 5, max = 30, message = "El numero de licencia debe tener entre {min} y {max} caracteres")
        @Pattern(regexp = "^[A-Z0-9-]+$",
                message = "El numero de licencia solo admite letras, digitos y guiones")
        String licenseNumber) {

    /**
     * La licencia se normaliza en mayusculas para que la restriccion de unicidad no dependa de
     * como venga escrita; el nombre solo pierde los espacios sobrantes.
     */
    public CreateDriverRequest {
        name = name == null ? null : name.trim();
        licenseNumber = licenseNumber == null ? null : licenseNumber.trim().toUpperCase(Locale.ROOT);
    }
}
