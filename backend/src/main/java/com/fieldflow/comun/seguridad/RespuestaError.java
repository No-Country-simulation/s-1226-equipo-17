package com.fieldflow.comun.seguridad;

import java.io.IOException;

import jakarta.servlet.http.HttpServletResponse;

/** Escribe un ErrorApi desde los filtros de seguridad, que corren antes de los controllers. */
final class RespuestaError {

    private RespuestaError() {
    }

    static void escribir(HttpServletResponse response, int status, String codigo, String mensaje) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"codigo\":\"" + codigo + "\",\"mensaje\":\"" + mensaje + "\",\"campos\":{}}");
    }
}
