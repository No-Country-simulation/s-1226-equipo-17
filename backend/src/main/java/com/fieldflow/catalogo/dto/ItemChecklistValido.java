package com.fieldflow.catalogo.dto;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.fieldflow.catalogo.TipoRespuesta;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

/**
 * Reglas de un ítem del checklist que dependen de su tipo (CU-14), cada una en su campo y con un solo mensaje por
 * campo: {@code tipoRespuesta} tiene que ser SI_NO, OPCION, NUMERO o TEXTO; un ítem OPCION lleva de 2 a 20 opciones
 * distintas (sin distinguir mayúsculas) de hasta 60 caracteres y los demás tipos no llevan opciones; la unidad solo
 * aplica a NUMERO y tiene hasta 20 caracteres. Con el tipo inválido no se evalúan opciones ni unidad. Mismo criterio
 * que {@link AtributoValido} para los datos de una categoría (CU-13).
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = ItemChecklistValido.Validador.class)
public @interface ItemChecklistValido {

    String TIPO_INVALIDO = "El tipo de respuesta no es válido.";
    String OPCIONES_LISTA = "Una lista necesita entre 2 y 20 opciones distintas, de hasta 60 caracteres.";
    String SOLO_OPCION = "Solo los ítems de opciones llevan opciones.";
    String UNIDAD_SOLO_NUMERO = "La unidad solo aplica a ítems numéricos.";
    String UNIDAD_LARGA = "La unidad no puede superar 20 caracteres.";

    int MINIMO_OPCIONES = 2;
    int MAXIMO_OPCIONES = 20;
    int MAXIMO_OPCION = 60;
    int MAXIMO_UNIDAD = 20;

    String message() default TIPO_INVALIDO;

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validador implements ConstraintValidator<ItemChecklistValido, ItemChecklistRequest> {

        @Override
        public boolean isValid(ItemChecklistRequest item, ConstraintValidatorContext contexto) {
            if (item == null) {
                return true;
            }
            contexto.disableDefaultConstraintViolation();
            TipoRespuesta tipo = item.tipo();
            if (tipo == null) {
                return violacion(contexto, "tipoRespuesta", TIPO_INVALIDO);
            }
            boolean valido = true;
            if (tipo == TipoRespuesta.OPCION && !opcionesValidas(item.opciones())) {
                valido = violacion(contexto, "opciones", OPCIONES_LISTA);
            } else if (tipo != TipoRespuesta.OPCION && item.opciones() != null) {
                valido = violacion(contexto, "opciones", SOLO_OPCION);
            }
            if (item.unidad() != null && tipo != TipoRespuesta.NUMERO) {
                valido = violacion(contexto, "unidad", UNIDAD_SOLO_NUMERO);
            } else if (item.unidad() != null && item.unidad().length() > MAXIMO_UNIDAD) {
                valido = violacion(contexto, "unidad", UNIDAD_LARGA);
            }
            return valido;
        }

        private static boolean opcionesValidas(List<String> opciones) {
            if (opciones == null || opciones.size() < MINIMO_OPCIONES || opciones.size() > MAXIMO_OPCIONES) {
                return false;
            }
            Set<String> vistas = new HashSet<>();
            for (String opcion : opciones) {
                if (opcion == null || opcion.isBlank() || opcion.length() > MAXIMO_OPCION
                        || !vistas.add(opcion.toLowerCase(Locale.ROOT))) {
                    return false;
                }
            }
            return true;
        }

        private static boolean violacion(ConstraintValidatorContext contexto, String campo, String mensaje) {
            contexto.buildConstraintViolationWithTemplate(mensaje).addPropertyNode(campo).addConstraintViolation();
            return false;
        }
    }
}
