package com.fieldflow.catalogo;

import java.util.List;

/**
 * Un ítem de la plantilla de checklist de un {@link TipoServicio} (CU-14), ya validado. Se guarda dentro de la lista
 * JSONB {@code tipos_servicio.items}; su posición es su lugar en la lista. {@code opciones} solo en OPCION y
 * {@code unidad} solo en NUMERO; si no, null.
 */
public record ItemChecklist(String texto, TipoRespuesta tipoRespuesta, List<String> opciones, String unidad,
        boolean obligatorio) {

    public ItemChecklist {
        opciones = opciones == null ? null : List.copyOf(opciones);
    }
}
