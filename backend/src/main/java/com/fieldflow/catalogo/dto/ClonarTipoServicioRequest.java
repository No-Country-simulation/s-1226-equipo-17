package com.fieldflow.catalogo.dto;

import com.fieldflow.clientes.dto.MaximoCaracteres;

import jakarta.validation.constraints.NotBlank;

/** Clonar un tipo de servicio (CU-14): el nombre del nuevo, con las mismas reglas que al crear. */
public record ClonarTipoServicioRequest(
        @NotBlank(message = "El nombre es obligatorio.")
        @MaximoCaracteres(value = 80, message = "El nombre no puede superar 80 caracteres.")
        String nombre) {

    public ClonarTipoServicioRequest {
        nombre = Recorte.obligatorio(nombre);
    }
}
