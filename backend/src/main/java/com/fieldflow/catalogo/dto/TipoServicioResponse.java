package com.fieldflow.catalogo.dto;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.fieldflow.catalogo.ItemChecklist;
import com.fieldflow.catalogo.TipoServicio;

/**
 * Forma del tipo de servicio en la API (CU-14): { id, nombre, categoria: { id, nombre }, fotosAntesMinimas,
 * fotosDespuesMinimas, activo, items } con los ítems en orden y su posición desde 1.
 */
public record TipoServicioResponse(UUID id, String nombre, CategoriaReferenciaResponse categoria,
        int fotosAntesMinimas, int fotosDespuesMinimas, boolean activo, List<ItemChecklistResponse> items) {

    public static TipoServicioResponse de(TipoServicio t) {
        List<ItemChecklist> items = t.getItems();
        List<ItemChecklistResponse> respuesta = new ArrayList<>(items.size());
        for (int i = 0; i < items.size(); i++) {
            respuesta.add(ItemChecklistResponse.de(items.get(i), i + 1));
        }
        return new TipoServicioResponse(t.getId(), t.getNombre(), CategoriaReferenciaResponse.de(t.getCategoria()),
                t.getFotosAntesMinimas(), t.getFotosDespuesMinimas(), t.isActivo(), respuesta);
    }
}
