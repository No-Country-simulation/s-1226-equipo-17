package com.fieldflow.catalogo;

import java.util.UUID;

/**
 * Lo que muestra la lista de tipos de servicio (CU-14), leído directo de la base por
 * {@link TipoServicioRepository#buscar}: {@code cantidadItems} lo calcula Postgres con {@code jsonb_array_length}, así
 * la lista no trae ni convierte el checklist completo de cada tipo (R4-002).
 */
public record TipoServicioResumen(UUID id, String nombre, UUID categoriaId, String categoriaNombre,
        int fotosAntesMinimas, int fotosDespuesMinimas, int cantidadItems, boolean activo) {
}
