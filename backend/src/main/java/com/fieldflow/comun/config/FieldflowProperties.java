package com.fieldflow.comun.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuración propia de FieldFlow (prefijo "fieldflow" en application.yml).
 *
 * @param cors          dominios que pueden llamar a la API desde el navegador
 * @param origenSecreto encabezado que agrega Cloudflare; si "valor" está vacío, el filtro no se aplica
 */
@ConfigurationProperties(prefix = "fieldflow")
public record FieldflowProperties(Cors cors, OrigenSecreto origenSecreto) {

    public record Cors(List<String> origenesPermitidos) {
    }

    public record OrigenSecreto(String encabezado, String valor) {

        public boolean activo() {
            return valor != null && !valor.isBlank();
        }
    }
}
