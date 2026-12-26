package com.fieldflow.comun.error;

import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** Traduce cualquier excepción al formato ErrorApi. Los controllers no arman errores a mano. */
@RestControllerAdvice
public class ManejadorErrores {

    private static final Logger log = LoggerFactory.getLogger(ManejadorErrores.class);

    @ExceptionHandler(NegocioException.class)
    ResponseEntity<ErrorApi> negocio(NegocioException ex) {
        return ResponseEntity.status(ex.getStatus()).body(new ErrorApi(ex.getCodigo(), ex.getMessage(), ex.getCampos()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ErrorApi> validacion(MethodArgumentNotValidException ex) {
        Map<String, String> campos = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(e -> campos.putIfAbsent(e.getField(), e.getDefaultMessage()));
        String mensaje = campos.values().stream().findFirst().orElse("Hay datos inválidos.");
        return ResponseEntity.badRequest().body(new ErrorApi("VALIDACION", mensaje, campos));
    }

    /**
     * Un parámetro de ruta o de consulta que no se puede convertir a su tipo (por ejemplo /api/sedes/abc o
     * activo=abc). El texto no lo define ningún issue (CU-02 S6 B).
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ErrorApi> parametroInvalido(MethodArgumentTypeMismatchException ex) {
        String mensaje = "El valor no es válido.";
        return ResponseEntity.badRequest().body(new ErrorApi("VALIDACION", mensaje, Map.of(ex.getName(), mensaje)));
    }

    /** La OT cambió desde que se abrió (@Version distinta). */
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ResponseEntity<ErrorApi> conflictoVersion(ObjectOptimisticLockingFailureException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ErrorApi("CONFLICTO_VERSION",
                "La orden fue modificada por otra persona. Vuelve a cargarla."));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ErrorApi> cuerpoInvalido(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest().body(new ErrorApi("VALIDACION", "El cuerpo del pedido no es válido."));
    }

    /** Un @PreAuthorize que falla llega acá: tiene que ser 403, no 500. */
    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ErrorApi> sinPermiso(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new ErrorApi("SIN_PERMISO",
                "No tienes permiso para esta acción."));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ErrorApi> rutaInexistente(NoResourceFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErrorApi("RUTA_NO_ENCONTRADA",
                "La ruta no existe."));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<ErrorApi> metodoNoPermitido(HttpRequestMethodNotSupportedException ex) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(new ErrorApi("METODO_NO_PERMITIDO",
                "El método no está permitido en esta ruta."));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ErrorApi> inesperado(Exception ex) {
        log.error("Error no controlado", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(new ErrorApi("ERROR_INTERNO",
                "Ocurrió un error inesperado. Intenta nuevamente."));
    }
}
