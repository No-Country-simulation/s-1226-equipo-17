package com.fieldflow.catalogo;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Las categorías de ejemplo de V5 en los tests. Todos los tests de categorías comparten la base: ninguno borra las
 * de ejemplo (ids fijos). Los que necesitan empezar sin categorías activas las apartan (las dejan de baja) y al
 * terminar las restauran.
 */
final class CategoriasDeEjemplo {

    static final String MAQUINARIA = "0c13a000-0000-4000-8000-000000000001";
    static final String CLIMATIZACION = "0c13a000-0000-4000-8000-000000000002";

    /** Para usar en SQL: {@code id in (...)}. */
    static final String IDS = "'" + MAQUINARIA + "', '" + CLIMATIZACION + "'";

    private CategoriasDeEjemplo() {
    }

    static boolean esDeEjemplo(String id) {
        return MAQUINARIA.equals(id) || CLIMATIZACION.equals(id);
    }

    /** Borra todas las categorías (con sus datos y sus tipos de servicio, CU-14) menos las de ejemplo. */
    static void borrarLasDemas(JdbcTemplate jdbc) {
        jdbc.update("delete from tipos_servicio where categoria_id not in (" + IDS + ")");
        jdbc.update("delete from atributos_categoria where categoria_id not in (" + IDS + ")");
        jdbc.update("delete from categorias where id not in (" + IDS + ")");
    }

    /** Las deja de baja: no aparecen en la lista por defecto y su nombre queda libre. */
    static void apartar(JdbcTemplate jdbc) {
        jdbc.update("update categorias set activo = false where id in (" + IDS + ")");
    }

    /**
     * Vuelve a dejar el nombre y el estado de V5. Antes hay que borrar las demás, para que el nombre esté libre.
     * Los tests no cambian sus datos (el de ejemplo los edita sin cambios).
     */
    static void restaurar(JdbcTemplate jdbc) {
        jdbc.update("update categorias set nombre = 'Maquinaria pesada', activo = true where id = ?::uuid",
                MAQUINARIA);
        jdbc.update("update categorias set nombre = 'Climatización', activo = true where id = ?::uuid",
                CLIMATIZACION);
    }
}
