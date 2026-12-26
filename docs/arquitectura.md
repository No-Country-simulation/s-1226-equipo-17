# Arquitectura de FieldFlow

Este documento cuenta cómo está armado FieldFlow **hoy**, según el código de la rama `main`, y qué partes faltan. Las reglas de cada caso de uso (rutas completas, campos, mensajes y criterios de aceptación) están en los [issues del repositorio](https://github.com/No-Country-simulation/s-1226-equipo-17/issues) y no se repiten acá. El modelo de datos está en [modelo-de-datos.md](modelo-de-datos.md). Las decisiones y sus motivos están en los ADR (ver el [índice de ADR](README.md#decisiones-de-arquitectura-adr)).

Lo que todavía no existe en el código está en la sección [Pendiente](#pendiente), con su CU y su issue.

## Contexto

Dos tipos de usuario usan la misma aplicación web: el administrador desde el escritorio y el técnico desde el celular (PWA). El cliente no es usuario del sistema.

```mermaid
flowchart TB
    admin["👤 Administrador (ADMIN)<br/>Carga clientes, sedes, técnicos y categorías.<br/>Crea, asigna y consulta OT."]
    tecnico["👤 Técnico (TECNICO)<br/>Descarga sus OT, las ejecuta sin conexión<br/>y sincroniza."]
    cliente["👤 Cliente<br/>No usa el sistema: da su conformidad<br/>en el celular del técnico."]

    fieldflow[["FieldFlow<br/>Gestión de servicios técnicos en campo"]]

    admin -- "web de escritorio" --> fieldflow
    tecnico -- "PWA en el celular" --> fieldflow
    cliente -. "conformidad en el celular del técnico (pendiente, CU-11)" .-> tecnico
```

## Contenedores

```mermaid
flowchart LR
    subgraph navegador["Navegador (escritorio o celular)"]
        spa["App web<br/>React 19 + Vite + TypeScript<br/>PWA (vite-plugin-pwa)"]
        sw["Service worker<br/>guarda solo la app:<br/>HTML, JS, CSS e íconos"]
        idb[("IndexedDB (Dexie)<br/>OT descargadas y cola de acciones<br/>del técnico")]
        ls[("localStorage<br/>sesión: token y usuario")]
        spa --- sw
        spa --- idb
        spa --- ls
    end

    subgraph backend["API (Spring Boot 4, Java 21)"]
        api["Monolito modular<br/>com.fieldflow.*<br/>JWT HS256 · Flyway · Swagger · Actuator"]
    end

    db[("PostgreSQL<br/>esquema por migraciones Flyway")]
    archivos[("Almacenamiento de fotos<br/>disco local y después Cloudflare R2<br/>(pendiente, CU-12)")]

    spa -- "HTTPS + JSON<br/>Authorization: Bearer token" --> api
    api -- "JPA / JDBC (pool Hikari)" --> db
    api -. "pendiente" .-> archivos
```

| Contenedor | Dónde vive en el repo | Despliegue previsto (CLAUDE.md) |
| --- | --- | --- |
| App web (admin y PWA del técnico) | `frontend/` | Cloudflare Pages |
| API | `backend/` | Railway |
| PostgreSQL | migraciones en `backend/src/main/resources/db/migration/`; en local, `docker-compose.yml` (Postgres 17) | Neon |
| Fotos | todavía no existe | Cloudflare R2 |

La configuración del backend está en `backend/src/main/resources/application.yml` y se completa con variables de entorno (sus nombres y cómo levantar todo en local están en el [README](../README.md)). Detalles que importan para la arquitectura:

- `spring.jpa.hibernate.ddl-auto: validate`: el esquema lo crea Flyway; Hibernate solo verifica que las entidades coincidan.
- `spring.jpa.open-in-view: false` y zona horaria UTC para JDBC.
- Pool de Hikari chico (`DB_POOL_SIZE`, 5 por defecto) pensado para Neon.
- Actuator expone solo `health` (con probes) y Swagger UI queda en `/swagger-ui.html` (`SWAGGER_HABILITADO` lo apaga).

## Backend: monolito modular

Un solo proceso de Spring Boot, con paquetes por dominio y no por capa técnica. Cada módulo sigue `controller` → `service` → `repository`, con DTOs en un subpaquete `dto` (nunca se devuelven entidades de JPA). Ver el [ADR 0001: monolito modular](adr/0001-monolito-modular.md).

```mermaid
flowchart TB
    subgraph comun["comun"]
        error["error<br/>ManejadorErrores · ErrorApi · NegocioException"]
        seguridad["seguridad<br/>SeguridadConfig · OrigenSecretoFilter"]
        paginacion["paginacion<br/>PaginaRequest · PaginaResponse · PaginaEnRango"]
        config["config<br/>FieldflowProperties"]
    end

    auth["auth<br/>login, JWT, técnicos<br/>(CU-01, CU-05)"]
    clientes["clientes<br/>clientes y sedes<br/>(CU-02, CU-03)"]
    catalogo["catalogo<br/>categorías y sus datos,<br/>tipos de servicio y checklist<br/>(CU-13, CU-14)"]

    equipos["equipos<br/>(pendiente, CU-04, CU-09)"]
    ordenes["ordenes<br/>(pendiente, CU-06 a CU-08, CU-11)"]
    evidencia["evidencia<br/>(pendiente, fotos)"]
    sync["sync<br/>(pendiente, CU-10, CU-12)"]

    auth --> comun
    clientes --> comun
    catalogo --> comun

    classDef pendiente stroke-dasharray: 5 5,color:#666
    class equipos,ordenes,evidencia,sync pendiente
```

| Paquete | Qué hay hoy | Rutas |
| --- | --- | --- |
| `com.fieldflow.auth` | `AuthController`, `AuthService`, `TokenService`, `AdminInicial`, `TecnicoController`, `TecnicoService`, entidad `Usuario`, enum `Rol` | `POST /api/auth/login`; `GET`, `POST /api/tecnicos`; `GET`, `PUT`, `DELETE /api/tecnicos/{id}` |
| `com.fieldflow.clientes` | `ClienteController`, `SedeController`, sus services, entidades `Cliente` y `Sede` | `GET`, `POST /api/clientes`; `GET`, `PUT`, `DELETE /api/clientes/{id}`; `GET`, `POST /api/clientes/{clienteId}/sedes`; `GET`, `PUT`, `DELETE /api/sedes/{id}` |
| `com.fieldflow.catalogo` | `CategoriaController`, `CategoriaService`, entidades `Categoria` y `AtributoCategoria`, enum `TipoDato`; `TipoServicioController`, `TipoServicioService`, entidad `TipoServicio` con sus ítems `ItemChecklist` en JSONB, enum `TipoRespuesta` | `GET`, `POST /api/categorias`; `GET`, `PUT`, `DELETE /api/categorias/{id}`; `GET`, `POST /api/tipos-servicio`; `GET`, `PUT`, `DELETE /api/tipos-servicio/{id}`; `POST /api/tipos-servicio/{id}/clonaciones` |
| `com.fieldflow.comun` | errores, seguridad, paginación y configuración compartidas | — |
| `com.fieldflow.equipos`, `ordenes`, `evidencia`, `sync` | solo `package-info.java` | ninguna todavía |

Fuera de `/api` hay rutas públicas de infraestructura: `/actuator/health/**`, `/v3/api-docs/**` y `/swagger-ui/**` (más `/swagger-ui.html`).

Reglas de diseño que ya se cumplen en el código:

- **Controllers finos:** reciben, validan con Bean Validation (`@Valid`) y delegan al service.
- **Errores de negocio:** el service lanza `NegocioException(status, codigo, mensaje)` con el código y el texto del issue; el controller no arma errores.
- **Bajas lógicas:** `DELETE` marca `activo = false` (`darDeBaja()` en la entidad) y responde `204`, aunque ya estuviera dado de baja.
- **Concurrencia en categorías:** editar o dar de baja una categoría la carga con bloqueo de escritura (`CategoriaRepository.buscarParaModificar`, `SELECT ... FOR UPDATE` con espera máxima de 5 segundos). La columna `version` (`@Version`) queda como respaldo. Los tipos de servicio siguen el mismo criterio (`TipoServicioRepository.buscarParaModificar`, `409 TIPO_SERVICIO_OCUPADO`), y crear o clonar un tipo bloquea también su categoría con `CategoriaService.buscarParaModificar` para no chocar con una baja simultánea (`409 CATEGORIA_INACTIVA` o, si vence la espera, `409 CATEGORIA_OCUPADA`; ver el [ADR 0008](adr/0008-checklist-de-tipos-de-servicio-en-jsonb.md)).
- **Configuración propia** con el prefijo `fieldflow` (`FieldflowProperties`): CORS, encabezado secreto de Cloudflare, JWT y administrador inicial.

## Frontend: organizado por funcionalidad

Una sola app React en `frontend/src/`. Un login común redirige según el rol a `/admin` o a `/tecnico`.

| Carpeta | Qué hay hoy |
| --- | --- |
| `app/` | `router.tsx` (rutas), `RequireRol.tsx` (protección por rol), `layouts.tsx` (`AdminLayout`, `TecnicoLayout`), `Inicio.tsx` y `queryClient.ts` |
| `api/` | `cliente.ts` (función `api()` con base `VITE_API_URL`, token y `ApiError`), `errores.ts`, `paginacion.ts`, `reintentos.ts` |
| `features/auth/` | `LoginPage`, esquema zod del login, sesión en `localStorage` y cierre de sesión |
| `features/clientes/` | `ClientesPage`, `ClienteDetallePage`, formularios de cliente y sede, hooks de TanStack Query |
| `features/tecnicos/` | `TecnicosPage`, `TecnicoForm`, hooks de TanStack Query |
| `features/catalogo/`, `ordenes/`, `mis-ot/`, `ejecucion/` | vacías (`.gitkeep`): ver [Pendiente](#pendiente) |
| `db/` | `db.ts`: base Dexie `fieldflow` con las tablas `ordenes` y `cola` |
| `sync/` | `cola.ts`: encolar acciones y leerlas por OT (sin envío al servidor todavía) |
| `shared/` | `components/Pendiente.tsx` (pantalla de "pendiente") y `paginacion/paginaEnRango.ts` |
| `test/` | utilidades de los tests (ver [plan-de-pruebas.md](plan-de-pruebas.md)) |

Rutas de la app (`app/router.tsx`):

| Ruta | Rol | Pantalla |
| --- | --- | --- |
| `/login` | — | `LoginPage` |
| `/admin/clientes`, `/admin/clientes/:clienteId` | `ADMIN` | `ClientesPage`, `ClienteDetallePage` |
| `/admin/tecnicos` | `ADMIN` | `TecnicosPage` |
| `/admin/ordenes`, `/admin/configuracion` | `ADMIN` | `Pendiente` (CU-06 a CU-08; CU-13 y CU-14) |
| `/tecnico/mis-ot`, `/tecnico/ot/:id` | `TECNICO` | `Pendiente` (CU-10 y CU-12; CU-11) |

- **Pantallas del admin:** siempre con conexión, con TanStack Query contra la API. Los errores `4xx` no se reintentan; los `5xx` y los de red se reintentan hasta 3 veces (`api/reintentos.ts`).
- **Pantallas del técnico:** leerán y escribirán solo en IndexedDB; `sync/` será el único módulo que hable con el servidor (pendiente, CU-10 a CU-12).
- **Service worker:** `vite.config.ts` configura `vite-plugin-pwa` para guardar solo los archivos de la app; las rutas `/api/` quedan fuera del fallback de navegación.

## Autenticación y autorización

La API no tiene estado: sin sesiones ni CSRF. Cada pedido trae un JWT firmado con HS256 (CU-01, [#1](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/1)).

```mermaid
sequenceDiagram
    autonumber
    actor U as Usuario
    participant W as App web (LoginPage)
    participant LS as localStorage
    participant A as API · AuthController
    participant S as AuthService / TokenService
    participant DB as PostgreSQL (usuarios)

    U->>W: email y contraseña, "Ingresar"
    W->>A: POST /api/auth/login {email, password}
    Note over A: /api/auth/** es público y no lee<br/>ningún token que venga en el pedido
    A->>S: login(pedido)
    S->>DB: buscar por email (sin mayúsculas), activo
    S->>S: comparar BCrypt (siempre, aunque no exista)
    alt credenciales válidas
        S->>S: firmar JWT HS256 (sub = id, rol, iat, exp)
        A-->>W: 200 {token, expiraEn, usuario}
        W->>LS: guardar sesión "fieldflow.sesion"
        W-->>U: ADMIN → /admin/ordenes · TECNICO → /tecnico/mis-ot
    else email inexistente, contraseña mala o usuario inactivo
        A-->>W: 401 CREDENCIALES_INVALIDAS
    end

    U->>W: usar una pantalla
    W->>A: GET /api/... con el encabezado Authorization: Bearer token
    alt token válido y rol permitido
        A-->>W: 200
    else token ausente, inválido o vencido
        A-->>W: 401 NO_AUTENTICADO
    else rol sin permiso para la ruta
        A-->>W: 403 SIN_PERMISO
    end
```

Lo que hace el código:

- **Token:** lo emite `TokenService` con el claim `rol` (`ADMIN` o `TECNICO`), `sub` (id del usuario), `iat` y `exp`. El secreto es `JWT_SECRETO` (al menos 32 bytes; sin él la app no arranca) y la duración, `JWT_DURACION` (12 h por defecto, propuesta de CU-01). El decoder exige `exp`.
- **Roles por ruta** (`SeguridadConfig`):

  | Ruta | Acceso |
  | --- | --- |
  | `OPTIONS /**`, `/api/auth/**`, `/actuator/health/**`, `/v3/api-docs/**`, `/swagger-ui/**`, `/swagger-ui.html` | público |
  | `/api/mis-ordenes`, `/api/mis-ordenes/**` | solo `TECNICO` (la regla ya está; los endpoints son de CU-10 y CU-12) |
  | resto de `/api/**` | solo `ADMIN` |
  | cualquier otra ruta | autenticado |

- **Cerrar sesión** no tiene endpoint: la app borra la sesión de `localStorage`. Una sesión vencida no se borra sola, para que el técnico siga trabajando sin conexión.
- **Contraseñas:** BCrypt (`PasswordEncoder`). El login compara siempre contra un hash, exista o no el usuario, para no revelar quién existe por la demora.
- **Administrador inicial:** `AdminInicial` crea el primer `ADMIN` al arrancar si la tabla `usuarios` está vacía y están definidas `ADMIN_INICIAL_EMAIL` y `ADMIN_INICIAL_PASSWORD`.
- **CORS:** solo para `/api/**`, con los orígenes de `CORS_ORIGENES` (`http://localhost:5173` por defecto); expone el encabezado `Location`.
- **Encabezado secreto de Cloudflare:** `OrigenSecretoFilter` rechaza con `403 SIN_PERMISO` los pedidos sin `X-Origen-Cloudflare` igual a `CLOUDFLARE_SECRETO`. Si la variable está vacía (en local), el filtro no se aplica. El health check queda libre.

## Formato de errores

Todos los errores salen con la misma forma, `ErrorApi`:

```json
{ "codigo": "VALIDACION", "mensaje": "…", "campos": { "email": "…" } }
```

`campos` siempre está (vacío si no aplica). Quién lo produce:

| Origen | Status y código |
| --- | --- |
| `NegocioException` lanzada por un service | el status y el código del issue (por ejemplo, `409 EMAIL_DUPLICADO`, `404 CLIENTE_NO_ENCONTRADO`). Puede traer `campos` cuando una regla de campo necesita datos guardados (por ejemplo, `400 VALIDACION` en `categoriaId` "La categoría no se puede cambiar.", CU-14) |
| Bean Validation del cuerpo (`@Valid`) | `400 VALIDACION`, un mensaje por campo en `campos`; `mensaje` es el del primero |
| Parámetro de ruta o consulta con tipo inválido | `400 VALIDACION` con el nombre del parámetro en `campos` |
| Cuerpo ilegible | `400 VALIDACION` |
| Sin token o token inválido (filtro de seguridad) | `401 NO_AUTENTICADO` |
| Rol sin permiso, o encabezado de Cloudflare ausente | `403 SIN_PERMISO` |
| Ruta inexistente | `404 RUTA_NO_ENCONTRADA` |
| Método no permitido | `405 METODO_NO_PERMITIDO` |
| Bloqueo optimista (`@Version`) | `409 CONFLICTO_VERSION` |
| Cualquier otra excepción | `500 ERROR_INTERNO` (se registra en el log) |

Los errores de la API los traduce `comun/error/ManejadorErrores`; los `401` y `403` de los filtros de seguridad los escribe `comun/seguridad/RespuestaError` con el mismo formato. En el frontend, `api/cliente.ts` convierte cualquier respuesta no exitosa en `ApiError` y `api/errores.ts` muestra el mensaje del servidor, salvo en un `500` o un error de red, donde muestra "Ocurrió un error inesperado. Intenta nuevamente.".

## Paginación común

Todas las listas (`/api/tecnicos`, `/api/clientes`, `/api/clientes/{clienteId}/sedes`, `/api/categorias`, `/api/tipos-servicio`) usan `comun/paginacion`:

- **Pedido:** `PaginaRequest` recibe `?pagina=0&tamano=20` (esos son los valores por defecto). `pagina` no puede ser negativa y `tamano` va de 1 a 100; `PaginaEnRango` además rechaza una página cuyo desplazamiento no cabe en un `int`. Fuera de rango, `400 VALIDACION` con `campos.pagina` o `campos.tamano`.
- **Filtros:** `activo` vale `true` por defecto en todas; `texto` (búsqueda sin mayúsculas) está en técnicos, clientes, categorías y tipos de servicio; tipos de servicio además filtra por `categoriaId`.
- **Respuesta:** `PaginaResponse` → `{ contenido, pagina, tamano, totalElementos, totalPaginas }`. En el frontend la tipa `api/paginacion.ts`, y `shared/paginacion/paginaEnRango.ts` vuelve a la última página válida si la actual quedó vacía (por ejemplo, después de una baja).

## Pendiente

Nada de esta sección existe todavía en el código. Se describe según los issues y CLAUDE.md; los detalles los define cada issue.

| Parte | CU e issue | Dónde va a ir |
| --- | --- | --- |
| Equipos de cada sede, con los datos de su categoría | CU-04 [#4](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/4) | paquete `equipos` |
| Historial del equipo | CU-09 [#9](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/9) | paquete `equipos` |
| Pantalla de categorías | CU-13 [#13](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/13) (el backend ya está) | `features/catalogo/` |
| Pantalla de tipos de servicio y checklists | CU-14 [#14](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/14) (el backend ya está) | `features/catalogo/` |
| Crear, asignar y consultar OT | CU-06 [#6](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/6), CU-07 [#7](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/7), CU-08 [#8](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/8) | paquete `ordenes`, `features/ordenes/` |
| Mis OT y descarga al celular | CU-10 [#10](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/10) | paquetes `ordenes` y `sync`, `features/mis-ot/`, `sync/`, `db/` |
| Ejecutar una OT sin conexión | CU-11 [#11](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/11) | `features/ejecucion/`, `db/`, `sync/` |
| Sincronizar y subir fotos | CU-12 [#12](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/12) | paquetes `sync` y `evidencia`, `sync/` |
| `409 ..._CON_OT_ABIERTAS` al dar de baja clientes, sedes y técnicos, y `CATEGORIA_CON_EQUIPOS` real | depende de CU-04 y CU-06 | hoy `CategoriaService.equiposActivos` devuelve siempre 0 |

### Flujo sin conexión (pendiente, CU-10 a CU-12)

Hoy solo existen la base local (`db/db.ts`) y la cola (`sync/cola.ts`), sin envío al servidor. La base tiene la tabla `ordenes` (OT descargadas con su estado local: `PENDIENTE_DE_SUBIR`, `SINCRONIZADA`, `CON_CONFLICTO`, `CON_ERROR`) y la tabla `cola` (acciones con un UUID generado en el celular, la OT, el tipo `INICIO`, `RESPUESTAS`, `OBSERVACIONES`, `FOTO` o `FINALIZACION` y la hora del celular). El flujo previsto según CLAUDE.md y los issues:

```mermaid
sequenceDiagram
    autonumber
    actor T as Técnico
    participant P as Pantallas del técnico
    participant IDB as IndexedDB (Dexie)
    participant SY as sync/ (frontend)
    participant API as API (módulos sync, ordenes, evidencia)

    Note over SY,API: Requiere conexión (CU-10)
    SY->>API: descargar las OT asignadas (/api/mis-ordenes)
    API-->>SY: OT con su version
    SY->>IDB: guardar en "ordenes"

    Note over T,IDB: Sin conexión (CU-11)
    T->>P: ejecutar el asistente de 7 pasos
    P->>IDB: guardar cada cambio y encolar la acción en "cola"

    Note over SY,API: Al volver la señal (CU-12)
    loop por OT, de la más antigua a la más reciente
        SY->>API: inicio → respuestas → observaciones → fotos → finalización
        alt todos los pasos aceptados (repetir un envío no duplica nada)
            API-->>SY: 2xx
            SY->>IDB: marcar SINCRONIZADA
        else 401
            SY->>SY: pausar y pedir iniciar sesión, sin borrar nada
        else 403 ORDEN_NO_ASIGNADA
            SY->>IDB: marcar CON_CONFLICTO y conservar la evidencia
        else otro error (por ejemplo 409 EVIDENCIA_INCOMPLETA o CONFLICTO_VERSION)
            SY->>SY: no enviar los pasos siguientes de esa OT (el estado local lo define CU-12)
        end
    end
```

Las fotos se subirán al backend, que las guardará detrás de una interfaz de almacenamiento (primero disco local, después Cloudflare R2); la base guardará solo sus datos. Ver el [ADR 0007: fotos subidas al backend](adr/0007-fotos-subidas-al-backend.md) y CU-12.
