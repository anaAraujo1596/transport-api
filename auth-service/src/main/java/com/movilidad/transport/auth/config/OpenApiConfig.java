package com.movilidad.transport.auth.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    private static final String SECURITY_SCHEME = "bearerAuth";

    @Value("${spring.application.name}")
    private String applicationName;

    /**
     * A diferencia del resto de servicios, aqui el esquema de seguridad no se aplica de forma
     * global: el login es publico y declararlo protegido confundiria a quien lea la
     * documentacion. Cada endpoint indica lo que necesita.
     */
    @Bean
    public OpenAPI authServiceOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Auth Service API")
                        .version("1.0.0")
                        .description("""
                                Emision de tokens JWT para la API de transporte. El token obtenido aqui
                                es el que aceptan order-service, driver-service y assignment-service.""")
                        .contact(new Contact().name("Equipo " + applicationName)))
                .components(new Components().addSecuritySchemes(SECURITY_SCHEME,
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Token obtenido en /auth/login")));
    }
}
