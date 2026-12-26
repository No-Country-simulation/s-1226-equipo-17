package com.fieldflow.catalogo.dto;

import java.util.UUID;

import com.fieldflow.catalogo.Categoria;

/** La categoría dentro de un tipo de servicio (CU-14): { id, nombre }. */
public record CategoriaReferenciaResponse(UUID id, String nombre) {

    public static CategoriaReferenciaResponse de(Categoria c) {
        return new CategoriaReferenciaResponse(c.getId(), c.getNombre());
    }
}
