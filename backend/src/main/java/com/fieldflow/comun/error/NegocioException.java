package com.fieldflow.comun.error;

import org.springframework.http.HttpStatus;

/**
 * Error esperado de una regla de negocio. El código y el mensaje salen del issue correspondiente.
 * Ejemplo: new NegocioException(HttpStatus.CONFLICT, "EVIDENCIA_INCOMPLETA", "No se puede finalizar...").
 */
public class NegocioException extends RuntimeException {

    private final HttpStatus status;
    private final String codigo;

    public NegocioException(HttpStatus status, String codigo, String mensaje) {
        super(mensaje);
        this.status = status;
        this.codigo = codigo;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCodigo() {
        return codigo;
    }
}
