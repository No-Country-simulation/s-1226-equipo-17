# Alcance del MVP

Qué entra en el MVP de FieldFlow, qué es propuesta, en qué estado está cada caso de uso y qué decisiones de producto ya se tomaron. El detalle de cada caso de uso (datos, reglas, endpoints, mensajes y criterios de aceptación) está en su issue; acá no se repite.

## Qué entra en el MVP

El MVP son los casos de uso **CU-01 a CU-14**. Cubren el recorrido completo de una OT: el administrador configura el catálogo y carga clientes, sedes, equipos y técnicos; crea la OT y la asigna; el técnico la descarga, la ejecuta sin conexión en el celular y sincroniza; el administrador consulta el resultado en el detalle de la OT y en el historial del equipo.

```mermaid
flowchart LR
    subgraph Admin["Administrador (web)"]
        CFG["Configura catálogo<br/>CU-13, CU-14"]
        CARGA["Carga clientes, sedes,<br/>equipos y técnicos<br/>CU-02 a CU-05"]
        CREA["Crea y asigna la OT<br/>CU-06, CU-07"]
        CONS["Consulta OT e historial<br/>CU-08, CU-09"]
    end
    subgraph Tecnico["Técnico (PWA en el celular)"]
        DESC["Descarga Mis OT<br/>CU-10"]
        EJEC["Ejecuta sin conexión<br/>CU-11"]
        SYNC["Sincroniza<br/>CU-12"]
    end
    CFG --> CARGA --> CREA --> DESC --> EJEC --> SYNC --> CONS
```

Ambos actores inician y cierran sesión con CU-01.

## Qué es propuesta

Los casos de uso **CU-15 a CU-18** salen de los wireframes de `docs/wireframes-fieldflow/propuestas/` y no están en la wiki. Cada issue dice que **todo el caso de uso es una propuesta** y puede cambiar. No se implementan hasta que el equipo los confirme.

| CU | Issue | Actor |
| --- | --- | --- |
| CU-15 Despacho del día | [#17](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/17) | Administrador |
| CU-16 Descargar informe de la OT | [#18](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/18) | Administrador |
| CU-17 Etiqueta QR del equipo | [#19](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/19) | Administrador |
| CU-18 Escanear el QR del equipo al iniciar la OT | [#20](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/20) | Técnico |

Dentro de los issues del MVP también hay puntos marcados **(propuesta)**, que todavía pueden cambiar. Por ejemplo: la duración de 12 horas del token (CU-01), los pasos del asistente de ejecución, el tope de 10 fotos por momento y la compresión a 1 MB y 1600 px (CU-11), y las notas de voz y la firma (CU-11 y CU-12). Las demás propuestas de `propuestas/` (disponibilidad del técnico, recorrido de la OT, notas de voz, firma) tampoco se implementan sin un issue.

## Estado de cada caso de uso

Estados: **hecho** (backend y pantalla mergeados en `main`), **en curso** (una parte mergeada o un PR abierto) y **pendiente** (sin código todavía).

| CU | Issue | Estado | PR |
| --- | --- | --- | --- |
| CU-01 Iniciar y cerrar sesión | [#1](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/1) | Hecho | Backend [#21](https://github.com/No-Country-simulation/s-1226-equipo-17/pull/21), pantalla [#22](https://github.com/No-Country-simulation/s-1226-equipo-17/pull/22) |
| CU-02 Gestionar clientes | [#2](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/2) | Hecho | Backend [#27](https://github.com/No-Country-simulation/s-1226-equipo-17/pull/27), pantalla [#28](https://github.com/No-Country-simulation/s-1226-equipo-17/pull/28) |
| CU-03 Gestionar sedes | [#3](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/3) | Hecho | Backend [#25](https://github.com/No-Country-simulation/s-1226-equipo-17/pull/25), pantalla [#26](https://github.com/No-Country-simulation/s-1226-equipo-17/pull/26) |
| CU-04 Gestionar equipos | [#4](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/4) | Hecho | Backend [#38](https://github.com/No-Country-simulation/s-1226-equipo-17/pull/38), pantalla [#39](https://github.com/No-Country-simulation/s-1226-equipo-17/pull/39) |
| CU-05 Gestionar técnicos | [#5](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/5) | Hecho | Backend [#23](https://github.com/No-Country-simulation/s-1226-equipo-17/pull/23), pantalla [#24](https://github.com/No-Country-simulation/s-1226-equipo-17/pull/24) |
| CU-06 Crear una OT | [#6](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/6) | Hecho | Backend [#40](https://github.com/No-Country-simulation/s-1226-equipo-17/pull/40), pantalla [#41](https://github.com/No-Country-simulation/s-1226-equipo-17/pull/41), bajas con OT abiertas y bloqueos [#42](https://github.com/No-Country-simulation/s-1226-equipo-17/pull/42) |
| CU-07 Asignar o reasignar técnico | [#7](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/7) | Pendiente | — |
| CU-08 Consultar OT | [#8](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/8) | En curso: PR pendiente | Pantallas en la rama `feature/cu-08-pantallas` |
| CU-09 Consultar el historial de un equipo | [#9](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/9) | Pendiente | — |
| CU-10 Ver y descargar Mis OT | [#10](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/10) | Pendiente | — |
| CU-11 Ejecutar una OT | [#11](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/11) | Pendiente | — |
| CU-12 Sincronizar | [#12](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/12) | Pendiente | — |
| CU-13 Gestionar categorías y datos de equipo | [#13](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/13) | En curso: backend hecho, pantalla pendiente | Backend [#29](https://github.com/No-Country-simulation/s-1226-equipo-17/pull/29) |
| CU-14 Gestionar tipos de servicio y checklists | [#14](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/14) | Pendiente | — |
| CU-15 a CU-18 | [#17](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/17) a [#20](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/20) | Propuesta | — |

En la app, las secciones que todavía no existen muestran una pantalla "pendiente" con su CU: el historial del equipo (CU-09) y Configuración (CU-13, CU-14) en `/admin`, y Mis OT (CU-10, CU-12) y Ejecutar OT (CU-11) en `/tecnico` (`frontend/src/app/router.tsx`).

Trabajo que no es un caso de uso:

| Qué | Estado | PR o rama |
| --- | --- | --- |
| Wireframes del MVP, propuestas y `CLAUDE.md` | Hecho | [#15](https://github.com/No-Country-simulation/s-1226-equipo-17/pull/15) |
| Scaffolding de backend, frontend y CI | Hecho | [#16](https://github.com/No-Country-simulation/s-1226-equipo-17/pull/16) |
| `CLAUDE.md` con la subida de fotos al backend y el formulario de crear OT | Hecho | [#30](https://github.com/No-Country-simulation/s-1226-equipo-17/pull/30) |
| Tests de pantalla con Testing Library y E2E con Playwright (job `e2e` del CI) | En curso: PR pendiente | Rama `feature/tests-pantalla-e2e` ([ADR 0006](adr/0006-tests-de-pantalla-y-e2e.md)) |
| Esta documentación | En curso | Rama `docs/documentacion-proyecto` |

## Decisiones de producto tomadas

| Decisión | Detalle | Fuente |
| --- | --- | --- |
| **Manda el issue** | Los issues CU-01 a CU-14 son la fuente de verdad. Si un wireframe, `CLAUDE.md` o un documento de `docs/` no coincide con un issue, manda el issue y se corrige lo otro. Las contradicciones se señalan, no se resuelven por cuenta propia | [CLAUDE.md](../CLAUDE.md) |
| **Las fotos se suben al backend** | El celular sube cada foto al backend con `PUT /api/mis-ordenes/{ordenId}/fotos/{fotoId}` (multipart, con el UUID generado en el celular) y el backend la guarda en un almacenamiento de archivos: primero disco local, después Cloudflare R2. El administrador la ve a través del backend con `GET /api/fotos/{fotoId}/archivo`. Las fotos nunca van en la base, que guarda solo sus datos, y las credenciales de R2 viven solo en el backend | [CU-12](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/12), [CU-08](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/8), [#30](https://github.com/No-Country-simulation/s-1226-equipo-17/pull/30) |
| **Observaciones: 1000 en el celular, 2000 en el servidor** | El celular limita las observaciones a 1000 caracteres ("Las observaciones no pueden superar 1000 caracteres.") y el servidor acepta hasta 2000 ("Las observaciones no pueden superar 2000 caracteres.") | [CU-11](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/11), [CU-12](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/12) |
| **El número de OT se muestra después de crearla** | El número es correlativo y lo asigna el servidor. El formulario no lo muestra antes: al recibir el `201`, la pantalla muestra "OT {numero} creada." y abre el detalle. Mientras el detalle (CU-08) no exista, vuelve a Órdenes (`/admin/ordenes`) con ese aviso | [CU-06](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/6) |
| **Crear OT en un formulario de una sola pantalla** | Tres secciones visibles a la vez: equipo (cliente → sede → equipo), servicio (tipo, fecha e instrucciones) y técnico opcional. Los botones "Dejar sin asignar" y "Elegir técnico" crean la OT, después de validar todo el formulario. Los wireframes `03` a `05` de admin muestran pasos separados: manda el issue | [CU-06](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/6) (HU-07) |
| **Ejecutar la OT en un asistente de 7 pasos** | Inicio → fotos de antes → checklist → fotos de después → observaciones → conformidad → resumen y cierre. En CU-11 los pasos del asistente están marcados **(propuesta)** | [CU-11](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/11) |
| **El técnico trabaja sin conexión** | Iniciar sesión requiere conexión; lo descargado se usa sin señal. Las pantallas del técnico leen y escriben solo en IndexedDB y el módulo `sync/` es el único que habla con el servidor. Los envíos son idempotentes y van por OT en un orden fijo (inicio, respuestas, observaciones, fotos, finalización); si un paso falla no se envían los siguientes de esa OT. Al finalizar, el servidor vuelve a validar la evidencia mínima (`409 EVIDENCIA_INCOMPLETA`) | [CU-10](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/10), [CU-11](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/11), [CU-12](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/12) |
| **El cliente no es usuario** | Su conformidad (nombre o motivo de ausencia, nunca los dos) se registra en el celular del técnico | [CU-11](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/11) |
| **Uso con guantes** | En la PWA todo lo que se toca mide al menos 48 px, las respuestas del checklist son botones grandes y los estados se muestran con texto, no solo con color | [CLAUDE.md](../CLAUDE.md) |
| **Las propuestas no se implementan** | Lo de `docs/wireframes-fieldflow/propuestas/` (despacho, QR, notas de voz, firma, etc.) no se implementa salvo que haya un issue para eso | [CLAUDE.md](../CLAUDE.md) |

### Contradicción señalada

`CLAUDE.md` dice que después de crear la OT se muestra "OT #N creada", pero CU-06 dice "OT {numero} creada." (sin `#` y con punto final). Manda el issue; hay que actualizar `CLAUDE.md`.
