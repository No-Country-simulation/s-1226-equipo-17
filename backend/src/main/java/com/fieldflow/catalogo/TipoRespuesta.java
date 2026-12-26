package com.fieldflow.catalogo;

/** Tipo de respuesta de un ítem del checklist (CU-14). */
public enum TipoRespuesta {
    SI_NO, OPCION, NUMERO, TEXTO;

    /** El tipo con ese nombre exacto, o null si no es ninguno de los cuatro. */
    public static TipoRespuesta desde(String nombre) {
        for (TipoRespuesta tipo : values()) {
            if (tipo.name().equals(nombre)) {
                return tipo;
            }
        }
        return null;
    }
}
