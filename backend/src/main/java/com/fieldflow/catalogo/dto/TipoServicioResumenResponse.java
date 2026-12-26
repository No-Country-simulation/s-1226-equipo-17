package com.fieldflow.catalogo.dto;

import java.util.UUID;

import com.fieldflow.catalogo.TipoServicioResumen;

/**
 * Elemento de la lista de tipos de servicio (CU-14): { id, nombre, categoria: { id, nombre }, fotosAntesMinimas,
 * fotosDespuesMinimas, cantidadItems, activo }.
 */
public record TipoServicioResumenResponse(UUID id, String nombre, CategoriaReferenciaResponse categoria,
        int fotosAntesMinimas, int fotosDespuesMinimas, int cantidadItems, boolean activo) {

    public static TipoServicioResumenResponse de(TipoServicioResumen t) {
        return new TipoServicioResumenResponse(t.id(), t.nombre(),
                new CategoriaReferenciaResponse(t.categoriaId(), t.categoriaNombre()), t.fotosAntesMinimas(),
                t.fotosDespuesMinimas(), t.cantidadItems(), t.activo());
    }
}
