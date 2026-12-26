package com.fieldflow.catalogo.dto;

import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

/**
 * Lectura estricta de números enteros y booleanos en los pedidos de CU-14, sin tocar la configuración global de
 * Jackson (otros endpoints dependen de ella). Un valor del tipo JSON equivocado (1.5, 2.0, "2", true para un entero; 1 o
 * "true" para un booleano; un objeto o una lista) no se convierte: se lee como ausente (null). Así la validación del
 * campo responde 400 VALIDACION en ese mismo campo con el mensaje del issue ("Las fotos mínimas de antes deben estar
 * entre 1 y 5.", "Indica si el ítem es obligatorio."), en vez de un cuerpo ilegible sin {@code campos}.
 */
final class Estricto {

    private Estricto() {
    }

    /** Solo un entero JSON que cabe en un int; cualquier otra cosa es null. */
    static final class Entero extends ValueDeserializer<Integer> {

        @Override
        public Integer deserialize(JsonParser p, DeserializationContext ctxt) {
            if (p.currentToken() == JsonToken.VALUE_NUMBER_INT && p.getNumberType() == JsonParser.NumberType.INT) {
                return p.getIntValue();
            }
            p.skipChildren();
            return null;
        }
    }

    /** Solo true o false de JSON; cualquier otra cosa es null. */
    static final class Booleano extends ValueDeserializer<Boolean> {

        @Override
        public Boolean deserialize(JsonParser p, DeserializationContext ctxt) {
            JsonToken token = p.currentToken();
            if (token == JsonToken.VALUE_TRUE || token == JsonToken.VALUE_FALSE) {
                return token == JsonToken.VALUE_TRUE;
            }
            p.skipChildren();
            return null;
        }
    }
}
