package com.fieldflow.comun.seguridad;

import java.util.List;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.fieldflow.comun.config.FieldflowProperties;

/**
 * API sin estado: sin sesiones ni CSRF, autenticación por JWT (el filtro del JWT se agrega en CU-01).
 * Público: login, health check y Swagger. Todo lo demás requiere token.
 */
@Configuration
@EnableConfigurationProperties(FieldflowProperties.class)
public class SeguridadConfig {

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, FieldflowProperties props) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new OrigenSecretoFilter(props.origenSecreto()), SecurityContextHolderFilter.class)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/api/auth/**", "/actuator/health/**",
                                "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((req, res, ex) -> RespuestaError.escribir(res, 401,
                                "NO_AUTENTICADO", "Tu sesión no es válida o venció."))
                        .accessDeniedHandler((req, res, ex) -> RespuestaError.escribir(res, 403,
                                "SIN_PERMISO", "No tienes permiso para esta acción.")));
        return http.build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(FieldflowProperties props) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(props.cors().origenesPermitidos());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        cors.setExposedHeaders(List.of("Location"));
        cors.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cors);
        return source;
    }
}
