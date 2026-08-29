package com.movilidad.transport.auth.config;

import com.movilidad.transport.auth.security.JwtAuthenticationFilter;
import com.movilidad.transport.auth.security.JwtService;
import com.movilidad.transport.auth.security.RestAccessDeniedHandler;
import com.movilidad.transport.auth.security.RestAuthenticationEntryPoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Configuracion de seguridad basada en {@link SecurityFilterChain}, sin herencia de
 * WebSecurityConfigurerAdapter ni {@code @EnableGlobalMethodSecurity}, que estan retirados
 * desde Spring Security 6.
 * <p>
 * La API es sin estado: no hay sesion ni CSRF que proteger porque no hay cookie de sesion que
 * un tercero pueda hacer viajar; la credencial va en la cabecera Authorization, que el navegador
 * no adjunta solo.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    /** Rutas abiertas: el login y lo necesario para operar y documentar el servicio. */
    private static final String[] PUBLIC_ENDPOINTS = {
            "/auth/login",
            "/actuator/health",
            "/actuator/health/**",
            "/actuator/info",
            "/v3/api-docs",
            "/v3/api-docs/**",
            "/swagger-ui.html",
            "/swagger-ui/**"
    };

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   JwtAuthenticationFilter jwtAuthenticationFilter,
                                                   RestAuthenticationEntryPoint authenticationEntryPoint,
                                                   RestAccessDeniedHandler accessDeniedHandler) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(PUBLIC_ENDPOINTS).permitAll()
                        .requestMatchers("/api/**").authenticated()
                        .requestMatchers("/actuator/**").hasRole("ADMIN")
                        // Cualquier ruta no contemplada arriba tambien exige token: es preferible
                        // que un endpoint nuevo nazca cerrado y haya que abrirlo a proposito.
                        .anyRequest().authenticated())
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public JwtAuthenticationFilter jwtAuthenticationFilter(JwtService jwtService) {
        return new JwtAuthenticationFilter(jwtService);
    }

    /**
     * Usuarios de la prueba. Las contrasenas llegan en claro desde la configuracion y se cifran
     * aqui: ni siquiera en memoria conviene tenerlas en texto plano.
     */
    @Bean
    public UserDetailsService userDetailsService(AuthUsersProperties properties, PasswordEncoder passwordEncoder) {
        List<UserDetails> usuarios = properties.users().stream()
                .map(definicion -> (UserDetails) User.withUsername(definicion.username())
                        .password(passwordEncoder.encode(definicion.password()))
                        .roles(definicion.roles().toArray(String[]::new))
                        .build())
                .toList();

        log.info("Usuarios cargados en memoria: {}",
                usuarios.stream().map(UserDetails::getUsername).toList());

        return new InMemoryUserDetailsManager(usuarios);
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Se obtiene del contexto en lugar de armar un ProviderManager a mano: asi Spring Security
     * conecta el UserDetailsService y el PasswordEncoder declarados arriba, y no hay que tocar
     * esta configuracion si manana los usuarios dejan de estar en memoria.
     */
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(List.of("*"));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setExposedHeaders(List.of(CorrelationIdFilter.HEADER));
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
