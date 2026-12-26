# Modelo de datos de FieldFlow

Este documento describe las tablas que existen **hoy** en PostgreSQL, tal como las crean las migraciones de Flyway de `backend/src/main/resources/db/migration/` (V1 a V7). Lo que todavía no tiene migración está en [Pendiente](#pendiente). La arquitectura general está en [arquitectura.md](arquitectura.md).

## Reglas generales

- **El esquema cambia solo con Flyway.** Hibernate corre con `ddl-auto: validate`: verifica que las entidades coincidan con las tablas, pero no las crea ni las modifica. Una migración ya mergeada no se edita: se agrega una nueva (`V8__...`). Flyway registra lo aplicado en su propia tabla, `flyway_schema_history`.
- **Identificadores:** todas las tablas usan `id UUID` como clave primaria. Los genera la aplicación (`UUID.randomUUID()`), no la base.
- **Bajas lógicas:** todas las tablas tienen `activo BOOLEAN NOT NULL DEFAULT TRUE`. Dar de baja pone `activo = false`; nunca se borra una fila.
- **Fechas:** `creado_en TIMESTAMPTZ NOT NULL DEFAULT now()` en todas las tablas, y la conexión JDBC trabaja en UTC.
- **Nombres:** tablas en plural y columnas en singular, en snake_case.

## Diagrama entidad-relación

```mermaid
erDiagram
    usuarios {
        uuid id PK
        varchar nombre "120, NOT NULL"
        varchar email UK "160, NOT NULL, único por lower(email)"
        varchar password_hash "100, NOT NULL, BCrypt"
        varchar rol "20, ADMIN o TECNICO"
        boolean activo "baja lógica"
        timestamptz creado_en
    }

    clientes {
        uuid id PK
        varchar nombre "160, NOT NULL"
        varchar email "160, opcional"
        varchar telefono "40, opcional"
        boolean activo "baja lógica"
        timestamptz creado_en
    }

    sedes {
        uuid id PK
        uuid cliente_id FK "NOT NULL, no cambia"
        varchar nombre "120, NOT NULL"
        varchar direccion "240, NOT NULL"
        varchar contacto_nombre "120, opcional"
        varchar contacto_telefono "40, opcional"
        boolean activo "baja lógica"
        timestamptz creado_en
    }

    categorias {
        uuid id PK
        varchar nombre UK "80, único por lower(nombre) entre activas"
        boolean activo "baja lógica"
        bigint version "bloqueo optimista"
        timestamptz creado_en
    }

    atributos_categoria {
        uuid id PK
        uuid categoria_id FK "NOT NULL"
        varchar nombre "80, NOT NULL"
        varchar tipo_dato "TEXTO, NUMERO, FECHA o LISTA"
        varchar unidad "20, opcional"
        jsonb opciones "solo en LISTA"
        boolean obligatorio
        integer posicion "orden, desde 1"
        boolean activo "baja lógica"
        timestamptz creado_en
    }

    tipos_servicio {
        uuid id PK
        uuid categoria_id FK "NOT NULL, no cambia"
        varchar nombre "80, único por categoría y lower(nombre) entre activos"
        integer fotos_antes_minimas "1 a 5"
        integer fotos_despues_minimas "1 a 5"
        jsonb items "lista ordenada de ítems del checklist"
        boolean activo "baja lógica"
        bigint version "bloqueo optimista"
        timestamptz creado_en
    }

    clientes ||--o{ sedes : "tiene"
    categorias ||--o{ atributos_categoria : "define"
    categorias ||--o{ tipos_servicio : "ofrece"
```

`usuarios` no tiene relaciones todavía: las tendrá cuando existan las OT (técnico asignado).

## Tablas

### `usuarios` (V1, CU-01 y CU-05)

Administradores y técnicos. Entidad `com.fieldflow.auth.Usuario`.

- `rol` tiene un `CHECK (rol IN ('ADMIN', 'TECNICO'))`.
- **Índice único `usuarios_email_unico` sobre `lower(email)`:** el email no distingue mayúsculas y no se repite, ni siquiera entre usuarios dados de baja. La aplicación además guarda el email normalizado (sin espacios y en minúsculas) y responde `409 EMAIL_DUPLICADO` antes de llegar al índice.
- `password_hash` guarda solo el hash BCrypt; la contraseña nunca se devuelve.
- Un usuario inactivo no puede iniciar sesión. El primer `ADMIN` lo crea `AdminInicial` al arrancar si la tabla está vacía.

Issues: [CU-01 #1](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/1), [CU-05 #5](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/5).

### `clientes` (V2, CU-02)

Entidad `com.fieldflow.clientes.Cliente`. Solo `nombre` es obligatorio; no hay índices únicos (dos clientes pueden llamarse igual).

Issue: [CU-02 #2](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/2).

### `sedes` (V3, CU-03)

Entidad `com.fieldflow.clientes.Sede`.

- `cliente_id` es clave foránea a `clientes (id)`. Una sede no cambia nunca de cliente: la columna está mapeada con `updatable = false`.
- **Índice `sedes_cliente_id`** (no único), porque las sedes se listan siempre por cliente.
- No se puede crear una sede en un cliente dado de baja (`409 CLIENTE_INACTIVO`).

Issue: [CU-03 #3](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/3).

### `categorias` (V4, CU-13)

Categorías de equipo. Entidad `com.fieldflow.catalogo.Categoria`.

- **Índice único parcial `categorias_nombre_activo_unico` sobre `lower(nombre)` `WHERE activo`:** el nombre no se repite entre las categorías activas, sin distinguir mayúsculas. Una categoría dada de baja libera su nombre.
- `version` es la columna de `@Version` (bloqueo optimista). La protección principal al editar o dar de baja es un bloqueo de escritura sobre la fila (`SELECT ... FOR UPDATE`, ver [arquitectura.md](arquitectura.md#backend-monolito-modular)); `version` queda como respaldo. Ver el [ADR 0004: categorías con datos dinámicos](adr/0004-categorias-con-datos-dinamicos.md).

### `atributos_categoria` (V4, CU-13)

Los "datos del equipo" que define cada categoría. Entidad `com.fieldflow.catalogo.AtributoCategoria`.

- `categoria_id` es clave foránea a `categorias (id)`, con el **índice `atributos_categoria_categoria_id`** (no único).
- `tipo_dato` tiene un `CHECK` con `TEXTO`, `NUMERO`, `FECHA` y `LISTA`.
- `opciones` es `JSONB` (una lista de textos) y solo se usa en los datos `LISTA`.
- `posicion` es el orden en que se piden los datos activos, desde 1.
- Un dato que se quita de la categoría no se borra: queda con `activo = false`, para conservar los valores que ya tengan los equipos. Que no haya dos datos con el mismo nombre en una categoría lo valida la API (`AtributosSinRepetir`); no hay índice único para eso.

Issue: [CU-13 #13](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/13).

### `tipos_servicio` (V6, CU-14)

Tipos de servicio de cada categoría, con la plantilla del checklist y las fotos mínimas. Entidad `com.fieldflow.catalogo.TipoServicio`.

- `categoria_id` es clave foránea a `categorias (id)`, con el **índice `tipos_servicio_categoria_id`** (no único). Un tipo no cambia nunca de categoría (`updatable = false`; la API responde `400` "La categoría no se puede cambiar."). No se crea (ni se clona) un tipo en una categoría dada de baja (`409 CATEGORIA_INACTIVA`).
- **Índice único parcial `tipos_servicio_nombre_activo_unico` sobre `(categoria_id, lower(nombre))` `WHERE activo`:** el nombre no se repite entre los tipos activos de la misma categoría, sin distinguir mayúsculas. En otra categoría sí se puede repetir, y un tipo dado de baja libera su nombre.
- `fotos_antes_minimas` y `fotos_despues_minimas` tienen un `CHECK` de 1 a 5.
- `items` es `JSONB` con la lista completa del checklist en su orden: `[{ "texto", "tipoRespuesta", "opciones", "unidad", "obligatorio" }]`. `tipoRespuesta` es `SI_NO`, `OPCION`, `NUMERO` o `TEXTO`; `opciones` solo en `OPCION` y `unidad` solo en `NUMERO` (si no, `null`). La posición (desde 1) es el lugar en la lista. Editar reemplaza la lista entera. Las reglas de cada ítem las valida la API; la base solo exige que sea una lista (`CHECK (jsonb_typeof(items) = 'array')`). Ver el [ADR 0008](adr/0008-checklist-de-tipos-de-servicio-en-jsonb.md).
- `version` es la columna de `@Version`. Editar y dar de baja cargan la fila con bloqueo de escritura (`SELECT ... FOR UPDATE`, espera máxima 5 s), como en categorías.
- Las OT copiarán `items` y las fotos mínimas al crearse (CU-06, pendiente), así que cambiar o dar de baja un tipo no afecta a las OT ya creadas.

Issue: [CU-14 #14](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/14).

### Datos iniciales (V5 y V7)

`V5__categorias_de_ejemplo.sql` carga dos categorías de ejemplo con ids fijos, que se editan y se dan de baja como cualquier otra:

| Categoría | Datos (`posicion`: nombre, tipo) |
| --- | --- |
| Maquinaria pesada | 1: Horómetro, `NUMERO` en h, obligatorio · 2: Combustible, `LISTA` · 3: Fecha de fabricación, `FECHA` |
| Climatización | 1: Frigorías, `NUMERO` en frig/h, obligatorio · 2: Refrigerante, `LISTA` · 3: Ubicación, `TEXTO` |

`V7__tipos_servicio_de_ejemplo.sql` carga tres tipos de servicio de ejemplo en esas categorías, con ids fijos (`0c14a000-…`), que se editan y se dan de baja como cualquier otro. Solo los inserta en las categorías de ejemplo que estén activas cuando corre la migración (`INSERT ... SELECT` desde `categorias` con `WHERE activo`): si una ya estaba dada de baja, sus tipos de ejemplo no se crean.

| Tipo de servicio | Categoría | Fotos mínimas (antes / después) | Ítems (en orden) |
| --- | --- | --- | --- |
| Mantenimiento preventivo 250 h | Maquinaria pesada | 1 / 1 | ¿El filtro de aire está limpio? (`SI_NO`) · Presión de aceite (`NUMERO`, psi) · Estado de las correas (`OPCION`: Bueno, Regular, Malo) · Número de serie del filtro instalado (`TEXTO`, opcional) |
| Reparación correctiva | Maquinaria pesada | 2 / 2 | Falla encontrada (`TEXTO`) · ¿Se reemplazaron repuestos? (`SI_NO`) · Horas de trabajo (`NUMERO`, h) · ¿El equipo quedó operativo? (`SI_NO`) |
| Mantenimiento preventivo | Climatización | 1 / 1 | ¿El filtro está limpio? (`SI_NO`) · Presión del refrigerante (`NUMERO`, psi) · Estado del serpentín (`OPCION`: Limpio, Sucio, Dañado) · Temperatura de salida (`NUMERO`, °C, opcional) |

Las migraciones no cargan usuarios: el administrador inicial sale de variables de entorno (`AdminInicial`).

## Datos en el celular (IndexedDB)

Aunque no son tablas de PostgreSQL, el frontend ya define su base local en `frontend/src/db/db.ts` (Dexie, base `fieldflow`, versión 1):

| Tabla | Clave | Índices | Para qué |
| --- | --- | --- | --- |
| `ordenes` | `id` (UUID de la OT) | `numero`, `estadoLocal` | OT descargadas por el técnico y su estado local |
| `cola` | `id` (UUID generado en el celular) | `otId`, `creadaEn` | acciones hechas sin conexión, pendientes de enviar |

Todavía no se usan desde ninguna pantalla: se completan con CU-10 a CU-12 (ver [arquitectura.md](arquitectura.md#flujo-sin-conexión-pendiente-cu-10-a-cu-12) y el [ADR 0005: trabajo sin conexión con IndexedDB](adr/0005-trabajo-sin-conexion-con-indexeddb.md)).

## Pendiente

Estas partes del modelo no tienen migración todavía. Se describen según CLAUDE.md; los campos y reglas exactos los define cada issue, y los nombres de tablas y columnas se fijan al escribir su migración.

| Qué | CU e issue | Qué se sabe hoy |
| --- | --- | --- |
| Equipos | CU-04 [#4](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/4) | Cada equipo pertenece a una sede y a una categoría. Los valores de los datos de su categoría irán en `JSONB`. Cuando exista, `CategoriaService.equiposActivos` (hoy siempre 0) pasará a contarlos y `CATEGORIA_CON_EQUIPOS` empezará a aplicarse. |
| Historial del equipo | CU-09 [#9](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/9) | Se arma a partir de las OT del equipo. |
| Órdenes de trabajo (OT) | CU-06 [#6](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/6), CU-07 [#7](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/7), CU-08 [#8](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/8) | Número correlativo, equipo, tipo de servicio, técnico (usuario `TECNICO`) opcional, estado (`PENDIENTE` → `ASIGNADA` → `EN_EJECUCION` → `FINALIZADA`) y `version` (`@Version`). Al crearse copia los ítems del checklist (`tipos_servicio.items`) y las fotos mínimas del tipo de servicio; un tipo dado de baja no se acepta (`409 TIPO_SERVICIO_INACTIVO`). |
| Contenido de la OT | CU-11 [#11](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/11), CU-12 [#12](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/12) | Respuestas del checklist (en `JSONB`), observaciones, conformidad (`nombre` o `motivoAusencia`, nunca los dos) y eventos de estado. |
| Fotos | CU-12 [#12](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/12), CU-08 [#8](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/8) | El archivo nunca va a la base: la tabla guardará la OT, el momento (`ANTES` o `DESPUES`), la clave del archivo en el almacenamiento y la fecha. El id lo genera el celular. Ver el [ADR 0007](adr/0007-fotos-subidas-al-backend.md). |
| `..._CON_OT_ABIERTAS` al dar de baja | CU-06 [#6](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/6) (propuesta) | Hoy dar de baja un cliente, una sede o un técnico no mira las OT, porque no existen. |
