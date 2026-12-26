package com.fieldflow.catalogo;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Los tipos de servicio de ejemplo de V7 en los tests (CU-14 S2). Todos los tests comparten la base: ninguno borra
 * los de ejemplo (ids fijos). Los demás tipos de servicio se borran antes y después de cada test que los crea.
 */
final class TiposServicioDeEjemplo {

    static final String PREVENTIVO_MAQUINARIA = "0c14a000-0000-4000-8000-000000000001";
    static final String CORRECTIVO_MAQUINARIA = "0c14a000-0000-4000-8000-000000000002";
    static final String PREVENTIVO_CLIMATIZACION = "0c14a000-0000-4000-8000-000000000003";

    /** Para usar en SQL: {@code id in (...)}. */
    static final String IDS = "'" + PREVENTIVO_MAQUINARIA + "', '" + CORRECTIVO_MAQUINARIA + "', '"
            + PREVENTIVO_CLIMATIZACION + "'";

    private TiposServicioDeEjemplo() {
    }

    /** Borra todos los tipos de servicio menos los de ejemplo. */
    static void borrarLosDemas(JdbcTemplate jdbc) {
        jdbc.update("delete from tipos_servicio where id not in (" + IDS + ")");
    }

    /** Vuelve a dejar el nombre y el estado de V7. Antes hay que borrar los demás, para que el nombre esté libre. */
    static void restaurar(JdbcTemplate jdbc) {
        jdbc.update("update tipos_servicio set nombre = 'Mantenimiento preventivo 250 h', activo = true"
                + " where id = ?::uuid", PREVENTIVO_MAQUINARIA);
        jdbc.update("update tipos_servicio set nombre = 'Reparación correctiva', activo = true where id = ?::uuid",
                CORRECTIVO_MAQUINARIA);
        jdbc.update("update tipos_servicio set nombre = 'Mantenimiento preventivo', activo = true"
                + " where id = ?::uuid", PREVENTIVO_CLIMATIZACION);
    }
}
