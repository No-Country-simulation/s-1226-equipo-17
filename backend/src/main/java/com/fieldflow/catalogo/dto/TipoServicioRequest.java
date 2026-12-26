package com.fieldflow.catalogo.dto;

import java.util.List;
import java.util.UUID;

import com.fieldflow.catalogo.ItemChecklist;
import com.fieldflow.clientes.dto.MaximoCaracteres;

import tools.jackson.databind.annotation.JsonDeserialize;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Datos de crear y editar un tipo de servicio (CU-14). {@code categoriaId} se envía solo al crear: es obligatorio en el
 * grupo {@link AlCrear}; al editar, si viene y es otra categoría, el servicio responde 400 "La categoría no se puede
 * cambiar.". {@code items} es la lista completa del checklist en su orden; omitirla equivale a una lista vacía. Los
 * errores de un ítem se informan en {@code items[n].campo}. El nombre único entre los tipos activos de la categoría lo
 * verifica el servicio (409 TIPO_SERVICIO_DUPLICADO). Las fotos mínimas se leen estrictas ({@link Estricto.Entero}):
 * un decimal o un texto da 400 en su campo, no se redondea ni se convierte.
 */
public record TipoServicioRequest(
        @NotNull(groups = TipoServicioRequest.AlCrear.class, message = "La categoría es obligatoria.")
        UUID categoriaId,

        @NotBlank(message = "El nombre es obligatorio.")
        @MaximoCaracteres(value = 80, message = "El nombre no puede superar 80 caracteres.")
        String nombre,

        @NotNull(message = TipoServicioRequest.MENSAJE_FOTOS_ANTES)
        @Min(value = 1, message = TipoServicioRequest.MENSAJE_FOTOS_ANTES)
        @Max(value = 5, message = TipoServicioRequest.MENSAJE_FOTOS_ANTES)
        @JsonDeserialize(using = Estricto.Entero.class)
        Integer fotosAntesMinimas,

        @NotNull(message = TipoServicioRequest.MENSAJE_FOTOS_DESPUES)
        @Min(value = 1, message = TipoServicioRequest.MENSAJE_FOTOS_DESPUES)
        @Max(value = 5, message = TipoServicioRequest.MENSAJE_FOTOS_DESPUES)
        @JsonDeserialize(using = Estricto.Entero.class)
        Integer fotosDespuesMinimas,

        @Size(min = 1, max = 50, message = "El checklist necesita entre 1 y 50 ítems.")
        List<@NotNull(message = "El ítem no puede estar vacío.") @Valid ItemChecklistRequest> items) {

    static final String MENSAJE_FOTOS_ANTES = "Las fotos mínimas de antes deben estar entre 1 y 5.";
    static final String MENSAJE_FOTOS_DESPUES = "Las fotos mínimas de después deben estar entre 1 y 5.";

    /** Reglas que solo se aplican al crear. */
    public interface AlCrear {
    }

    public TipoServicioRequest {
        nombre = Recorte.obligatorio(nombre);
        items = Recorte.lista(items);
    }

    /** Los ítems ya validados, en su orden. */
    public List<ItemChecklist> aItems() {
        return items.stream().map(ItemChecklistRequest::aItem).toList();
    }
}
