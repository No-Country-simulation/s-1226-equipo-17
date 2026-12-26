package com.fieldflow.catalogo.dto;

import java.util.List;

import com.fieldflow.catalogo.ItemChecklist;
import com.fieldflow.catalogo.TipoRespuesta;
import com.fieldflow.clientes.dto.MaximoCaracteres;

import tools.jackson.databind.annotation.JsonDeserialize;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Un ítem del checklist dentro de {@link TipoServicioRequest} (CU-14). {@code tipoRespuesta} llega como texto para
 * poder responder "El tipo de respuesta no es válido." en {@code items[n].tipoRespuesta} en vez de un cuerpo
 * ilegible. Las reglas que dependen del tipo (opciones y unidad) las valida {@link ItemChecklistValido}. Unidad en
 * blanco y lista de opciones vacía cuentan como ausentes. {@code obligatorio} se lee estricto
 * ({@link Estricto.Booleano}): solo true o false; 1 o "true" dan 400 en {@code items[n].obligatorio}.
 */
@ItemChecklistValido
public record ItemChecklistRequest(
        @NotBlank(message = "El texto del ítem es obligatorio.")
        @MaximoCaracteres(value = 200, message = "El texto del ítem no puede superar 200 caracteres.")
        String texto,

        String tipoRespuesta,

        List<String> opciones,

        String unidad,

        @NotNull(message = "Indica si el ítem es obligatorio.")
        @JsonDeserialize(using = Estricto.Booleano.class)
        Boolean obligatorio) {

    public ItemChecklistRequest {
        texto = Recorte.obligatorio(texto);
        tipoRespuesta = Recorte.obligatorio(tipoRespuesta);
        opciones = Recorte.opciones(opciones);
        unidad = Recorte.opcional(unidad);
    }

    /** El tipo pedido, o null si no es válido. */
    public TipoRespuesta tipo() {
        return TipoRespuesta.desde(tipoRespuesta);
    }

    /** El ítem ya validado. */
    public ItemChecklist aItem() {
        return new ItemChecklist(texto, tipo(), opciones, unidad, obligatorio);
    }
}
