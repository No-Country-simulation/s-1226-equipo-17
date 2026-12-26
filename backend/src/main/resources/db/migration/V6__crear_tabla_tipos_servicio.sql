-- CU-14: tipos de servicio de cada categoría, con la plantilla del checklist y las fotos mínimas. Baja lógica.
-- items: la lista completa de ítems del checklist en su orden (JSONB, ver ADR 0008). Cada ítem es
-- { "texto", "tipoRespuesta", "opciones", "unidad", "obligatorio" }; la posición es el orden en la lista (desde 1).
-- Al editar se reemplaza la lista entera. Las OT copian los ítems y las fotos mínimas al crearse (CU-06).
-- version: control optimista de JPA (@Version), como red de seguridad del bloqueo al editar y dar de baja.
CREATE TABLE tipos_servicio (
    id                    UUID        PRIMARY KEY,
    categoria_id          UUID        NOT NULL REFERENCES categorias (id),
    nombre                VARCHAR(80) NOT NULL,
    fotos_antes_minimas   INTEGER     NOT NULL CHECK (fotos_antes_minimas BETWEEN 1 AND 5),
    fotos_despues_minimas INTEGER     NOT NULL CHECK (fotos_despues_minimas BETWEEN 1 AND 5),
    items                 JSONB       NOT NULL CHECK (jsonb_typeof(items) = 'array'),
    activo                BOOLEAN     NOT NULL DEFAULT TRUE,
    version               BIGINT      NOT NULL DEFAULT 0,
    creado_en             TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- El nombre es único entre los tipos de servicio activos de la misma categoría, sin distinguir mayúsculas.
CREATE UNIQUE INDEX tipos_servicio_nombre_activo_unico ON tipos_servicio (categoria_id, lower(nombre)) WHERE activo;

CREATE INDEX tipos_servicio_categoria_id ON tipos_servicio (categoria_id);
