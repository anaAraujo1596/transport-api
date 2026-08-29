package com.movilidad.transport.auth.security;

import com.movilidad.transport.auth.config.CorrelationIdFilter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Duration;
import java.util.List;

import static com.jayway.jsonpath.JsonPath.read;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Recorre la cadena de seguridad completa, con los filtros activos: es la unica forma de
 * comprobar de verdad que /auth/login queda publico y que /api/** no.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityFilterChainTest {

    private static final String CREDENCIALES = """
            {"username":"operador","password":"operador123"}""";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Test
    @DisplayName("/auth/login es publico y devuelve un token utilizable")
    void loginIsPublicAndReturnsAToken() throws Exception {
        MvcResult resultado = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CREDENCIALES))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value(notNullValue()))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.username").value("operador"))
                .andExpect(jsonPath("$.roles[0]").value("OPERADOR"))
                .andExpect(jsonPath("$.expiresIn").value(Duration.ofMinutes(30).toSeconds()))
                .andReturn();

        String token = read(resultado.getResponse().getContentAsString(), "$.accessToken");

        assertThat(jwtService.parse(token).getSubject()).isEqualTo("operador");
    }

    @Test
    @DisplayName("Los roles viajan en el token sin el prefijo ROLE_")
    void tokenCarriesRolesWithoutSpringPrefix() throws Exception {
        String token = tokenDe("admin", "admin123");

        assertThat(jwtService.extractRoles(jwtService.parse(token)))
                .containsExactlyInAnyOrder("ADMIN", "OPERADOR");
    }

    @Test
    @DisplayName("Credenciales incorrectas devuelven 401 sin revelar si el usuario existe")
    void wrongPasswordIsRejected() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"operador","password":"equivocada"}"""))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value("Usuario o contrasena incorrectos"));
    }

    @Test
    @DisplayName("Un usuario inexistente devuelve exactamente el mismo error")
    void unknownUserGetsTheSameError() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"fantasma","password":"loquesea"}"""))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value("Usuario o contrasena incorrectos"));
    }

    @Test
    void loginWithoutPasswordIsRejectedWithValidationError() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"operador"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.violations[0].field").value("password"));
    }

    @Test
    @DisplayName("/api/** sin token responde 401 con el cuerpo de error estandar")
    void protectedEndpointRejectsRequestWithoutToken() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.path").value("/api/auth/me"));
    }

    @Test
    @DisplayName("/api/** con el token del login responde 200")
    void protectedEndpointAcceptsTokenFromLogin() throws Exception {
        String token = tokenDe("operador", "operador123");

        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("operador"))
                .andExpect(jsonPath("$.roles").value(List.of("OPERADOR")));
    }

    @Test
    @DisplayName("Un token con firma alterada se rechaza")
    void protectedEndpointRejectsTamperedToken() throws Exception {
        String token = tokenDe("operador", "operador123");
        String alterado = token.substring(0, token.length() - 4) + "AAAA";

        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + alterado))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("Una cabecera Authorization sin el esquema Bearer se ignora")
    void protectedEndpointRejectsNonBearerHeader() throws Exception {
        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Basic b3BlcmFkb3I="))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Un token emitido por otro emisor no sirve aqui")
    void protectedEndpointRejectsTokenFromAnotherIssuer() throws Exception {
        JwtService otroEmisor = new JwtService(new JwtProperties(
                "clave-solo-para-pruebas-auth-service-0123456789ab", "otro-emisor", Duration.ofMinutes(30)));

        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + otroEmisor.generateToken("operador", List.of("OPERADOR"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("El actuator de salud queda abierto para las sondas de despliegue")
    void healthEndpointStaysPublic() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Toda respuesta lleva el identificador de correlacion")
    void everyResponseCarriesTheCorrelationId() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(header().exists(CorrelationIdFilter.HEADER));
    }

    private String tokenDe(String username, String password) throws Exception {
        MvcResult resultado = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"%s"}""".formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn();

        return read(resultado.getResponse().getContentAsString(), "$.accessToken");
    }
}
