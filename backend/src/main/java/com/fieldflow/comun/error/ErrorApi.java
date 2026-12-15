package com.fieldflow.comun.error;

import java.util.Map;

/**
 * Formato único de error de la API: { "codigo", "mensaje", "campos" }.
 * "campos" indica qué campo tiene problemas, por ejemplo "atributos.{id}" o "items[n].texto".
 */
public record ErrorApi(String codigo, String mensaje, Map<String, String> campos) {

    public ErrorApi(String codigo, String mensaje) {
        this(codigo, mensaje, Map.of());
    }
}
