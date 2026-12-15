package com.fieldflow.comun.seguridad;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.web.filter.OncePerRequestFilter;

import com.fieldflow.comun.config.FieldflowProperties.OrigenSecreto;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Rechaza los pedidos que no pasaron por Cloudflare. Cloudflare agrega un encabezado secreto
 * (Transform Rule) y acá se verifica. Así, quien llame directo a Railway queda afuera.
 * El health check queda libre porque Railway lo consulta directo.
 */
public class OrigenSecretoFilter extends OncePerRequestFilter {

    private final OrigenSecreto config;

    public OrigenSecretoFilter(OrigenSecreto config) {
        this.config = config;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !config.activo() || request.getRequestURI().startsWith("/actuator/health");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String recibido = request.getHeader(config.encabezado());
        if (recibido == null || !MessageDigest.isEqual(
                recibido.getBytes(StandardCharsets.UTF_8), config.valor().getBytes(StandardCharsets.UTF_8))) {
            RespuestaError.escribir(response, HttpServletResponse.SC_FORBIDDEN, "SIN_PERMISO",
                    "No tienes permiso para esta acción.");
            return;
        }
        chain.doFilter(request, response);
    }
}
