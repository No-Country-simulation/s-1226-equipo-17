package com.fieldflow.comun.error;

import java.util.Map;

import org.springframework.http.HttpStatus;

/**
 * Error esperado de una regla de negocio. El código y el mensaje salen del issue correspondiente.
 * Ejemplo: new NegocioException(HttpStatus.CONFLICT, "EVIDENCIA_INCOMPLETA", "No se puede finalizar...").
 */
public class NegocioException extends RuntimeException {

    private final HttpStatus status;
    private final String codigo;
    private final Map<String, String> campos;

    public NegocioException(HttpStatus status, String codigo, String mensaje) {
        this(status, codigo, mensaje, Map.of());
    }

    /**
     * Con {@code campos}: para una regla que solo se puede validar con datos guardados pero se informa como un error
     * de campo, por ejemplo 400 VALIDACION en {@code categoriaId} "La categoría no se puede cambiar." (CU-14).
     */
    public NegocioException(HttpStatus status, String codigo, String mensaje, Map<String, String> campos) {
        super(mensaje);
        this.status = status;
        this.codigo = codigo;
        this.campos = Map.copyOf(campos);
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCodigo() {
        return codigo;
    }

    public Map<String, String> getCampos() {
        return campos;
    }
}
