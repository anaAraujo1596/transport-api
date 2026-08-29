package com.movilidad.transport.assignment.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    private static final String SECURITY_SCHEME = "bearerAuth";

    @Value("${spring.application.name}")
    private String applicationName;

    @Bean
    public OpenAPI assignmentServiceOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Assignment Service API")
                        .version("1.0.0")
                        .description("""
                                Asignacion de conductores a ordenes de transporte. Consulta order-service
                                y driver-service antes de registrar cada asignacion.""")
                        .contact(new Contact().name("Equipo " + applicationName)))
                .components(new Components().addSecuritySchemes(SECURITY_SCHEME,
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Token emitido por el auth-service; se reenvia a los servicios consultados")))
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME));
    }
}
