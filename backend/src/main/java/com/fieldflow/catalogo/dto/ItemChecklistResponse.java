package com.fieldflow.catalogo.dto;

import java.util.List;

import com.fieldflow.catalogo.ItemChecklist;
import com.fieldflow.catalogo.TipoRespuesta;

/** Un ítem del checklist (CU-14): { posicion, texto, tipoRespuesta, opciones, unidad, obligatorio }. */
public record ItemChecklistResponse(int posicion, String texto, TipoRespuesta tipoRespuesta, List<String> opciones,
        String unidad, boolean obligatorio) {

    public static ItemChecklistResponse de(ItemChecklist item, int posicion) {
        return new ItemChecklistResponse(posicion, item.texto(), item.tipoRespuesta(), item.opciones(), item.unidad(),
                item.obligatorio());
    }
}
