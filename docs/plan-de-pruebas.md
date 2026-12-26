# Plan de pruebas

Cómo se prueba FieldFlow hoy: qué niveles hay, qué cubre cada uno, cómo se corren y qué falta.
Este documento describe lo que existe en el código. Lo que todavía no existe se marca como **pendiente** con su CU.
Se actualiza en el mismo PR que agrega o cambia tests (ver [docs/README.md](README.md)).

Los criterios de aceptación de cada caso de uso están en los issues y no se repiten acá:
[CU-01](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/1),
[CU-02](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/2),
[CU-03](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/3),
[CU-05](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/5),
[CU-13](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/13),
[CU-14](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/14).

## Reglas generales

- **Cada criterio de aceptación de un issue se convierte en al menos un test** (`CLAUDE.md`, sección Tests). Las clases de integración del backend lo dicen en su encabezado (por ejemplo, `ClienteIntegrationTest`: "Criterios de aceptación de CU-02 (issue #2)") y marcan los criterios con `CA:`.
- **TDD obligatorio en las reglas críticas** (`CLAUDE.md`):
  - transiciones de estado de la OT y las que no se permiten (por ejemplo, reasignar una OT en ejecución);
  - validación al finalizar: fotos mínimas, checklist sin responder y conformidad;
  - sincronización: idempotencia, conflicto por `version` y resultado por acción.

  Ninguna de estas reglas está implementada todavía (las OT empiezan con CU-06; el trabajo sin conexión y la sincronización son CU-10 a CU-12). Cuando se implementen, el test se escribe primero.
- **CRUD e interfaz:** no se exige TDD. Igual se agregan tests de pantalla para los comportamientos visibles que piden los issues (textos exactos, avisos, confirmaciones). Ver [ADR 0006](adr/0006-tests-de-pantalla-y-e2e.md). El resto de la interfaz se prueba a mano.
- **Los mensajes se comparan con el texto exacto del issue.** Los mensajes que no están en el issue se señalan en el PR y en el test (por ejemplo, en `CategoriaRequestValidacionTest` y `CategoriaIntegrationTest`).

## Niveles y herramientas

Versiones del backend: las fija `spring-boot-starter-parent` 4.2.0 (`backend/pom.xml`). Las de la tabla son las que resuelve Maven hoy (`./mvnw dependency:list`).
Versiones del frontend: los rangos de `frontend/package.json`.

| Nivel | Herramientas | Dónde están | Qué se prueba | Por qué en este nivel |
| --- | --- | --- | --- | --- |
| Validación de DTOs (backend) | JUnit Jupiter 6.1.3, AssertJ 3.27.7, `jakarta.validation.Validator` (sin Spring) | `backend/src/test/java/**/dto/*ValidacionTest.java` y `comun/paginacion/PaginaRequestValidacionTest.java` | Reglas de entrada de cada `...Request`: obligatorios, largos, formatos, el campo exacto que se informa en `campos` (por ejemplo `atributos[n].opciones`) y su mensaje. | Son rápidos (milisegundos) y prueban cada regla de campo por separado, sin levantar la app ni la base. |
| Unitarios con dobles (backend) | JUnit Jupiter, Mockito 5.24.0, `spring-test` (`MockHttpServletRequest`) | `AuthServiceTest`, `TecnicoServiceTest`, `CategoriaServiceTest`, `TipoServicioServiceTest`, `AdminInicialTest`, `comun/seguridad/*Test.java` | Casos difíciles de provocar con la base real: dos pedidos simultáneos que pasan el chequeo previo y los frena el índice único (409, no 500), costo parejo del login en los tres casos de 401, arranque con admin inicial o configuración inválida, filtro del encabezado secreto. | Aíslan una regla del service o de la configuración y fuerzan el caso límite con un doble. |
| Integración (backend) | Spring Boot Test (`@SpringBootTest` + `@AutoConfigureMockMvc`), MockMvc, Testcontainers 2.0.5 con `postgres:17` (`TestcontainersConfiguration`) | `*IntegrationTest.java` | Cada endpoint de punta a punta: seguridad (401/403 por rol), validación, reglas de negocio, formato de error `{ codigo, mensaje, campos }`, paginación, migraciones de Flyway contra Postgres real (JSONB, índices únicos, bajas lógicas). `CategoriaConcurrenciaIntegrationTest` corre dos transacciones en dos hilos para probar el bloqueo pesimista y `@Version` (CU-13 S7). `CategoriaBloqueoIntegrationTest` retiene el bloqueo de una categoría más de 5 s y verifica que editar o dar de baja responde `409 CATEGORIA_OCUPADA`, no `500`; `TipoServicioBloqueoIntegrationTest` hace lo mismo con un tipo de servicio (`409 TIPO_SERVICIO_OCUPADO`). `TipoServicioCategoriaBloqueoIntegrationTest` (CU-14 S3) da de baja una categoría con `CategoriaService.darDeBaja` en una transacción que todavía no confirmó y, mientras tanto, crea o clona un tipo en ella: el pedido espera y responde `409 CATEGORIA_INACTIVA` sin crear nada; también retiene el bloqueo de la categoría más de 5 s y verifica `409 CATEGORIA_OCUPADA` al crear y al clonar, y crea un tipo con el nombre al que otro tipo se está renombrando sin confirmar: el alta espera al índice único y responde `409 TIPO_SERVICIO_DUPLICADO`, sin bloqueo mutuo ni `500`. En las carreras se comprueba que el pedido realmente esperó a la otra transacción (tardó al menos la pausa y menos que el tope de 5 s). | Solo con la base real se ven las restricciones de la base, las migraciones y la concurrencia. Por eso no se usa H2. |
| Arranque (backend) | Spring Boot Test + Testcontainers | `BackendApplicationTests` | Que el contexto completo arranca. | Detecta errores de configuración antes que cualquier otro test. |
| Unitarios (frontend) | Vitest ^5.1.2 en entorno `node`, `fake-indexeddb` ^6.2.9 | `frontend/src/**/*.test.ts` | Esquemas de zod (`esquema*.test.ts`), módulos de API (`*Api.test.ts`), manejo de errores y reintentos (`api/`), sesión y cierre de sesión, cola de sincronización en IndexedDB (`sync/cola.test.ts`), página válida tras una baja. | El front repite las reglas para avisar antes de enviar; estos tests verifican que coincidan con las del backend sin levantar nada. |
| Render inicial (frontend) | Vitest en `node` + `renderToString` de React | `frontend/src/**/*.test.tsx` que no son `.interaccion` | El HTML del primer render de algunas pantallas (columnas, etiquetas, formularios). | Barato; no permite interactuar. |
| Componentes / pantallas (frontend) | Vitest + Testing Library (`@testing-library/react` ^16.3.3, `user-event` ^14.6.15, `jest-dom` ^8.0.0) en `jsdom` ^31.3.0 | `frontend/src/**/*.interaccion.test.tsx` | Lo que ve y hace el usuario: errores bajo cada campo, 401 sobre el formulario del login, "Ingresar" deshabilitado mientras espera, avisos "Cliente guardado.", "Sede guardada.", "Técnico guardado.", confirmaciones de baja, redirección por rol. La API se simula reemplazando `fetch` (`src/test/apiFalsa.ts`) y se usa el mismo `QueryClient` que la app. | Cubre los criterios de aceptación visibles sin backend. Detalle en [ADR 0006](adr/0006-tests-de-pantalla-y-e2e.md). |
| E2E | Playwright `@playwright/test` ^1.66.1, solo Chromium | `frontend/e2e/*.spec.ts` | Recorrido del admin contra el backend real y una base de prueba: login → crear cliente → detalle → crear, editar y dar de baja una sede → dar de baja el cliente; y login con contraseña incorrecta. | Es lo único que prueba front, back y base juntos. Se mantiene corto porque es lento y necesita levantar todo. |

Configuración relevante:

- **Backend:** `backend/src/test/resources/config/application.properties` define un secreto JWT solo para tests. `TestBackendApplication` permite levantar la app en local con el Postgres de Testcontainers.
- **Vitest** (`frontend/vite.config.ts`): entorno `node` por defecto; cada test de pantalla elige jsdom con `// @vitest-environment jsdom` en la primera línea. `src/test/setup.ts` carga `fake-indexeddb` y un `localStorage` en memoria; `src/test/setupDom.ts` registra los matchers de jest-dom y desmonta lo renderizado. Vitest excluye `e2e/**`.
- **Playwright** (`frontend/playwright.config.ts`): un worker, sin `webServer` (backend, frontend y base se levantan aparte), 1 reintento en CI, traza y captura solo si falla.

## Cómo correr cada nivel

### En local

| Qué | Comando | Requisitos |
| --- | --- | --- |
| Todo el backend (validación, unitarios, integración) | `cd backend && ./mvnw test` | Docker corriendo (Testcontainers levanta `postgres:17`). No hace falta `docker compose`. |
| Una sola clase del backend | `cd backend && ./mvnw test -Dtest=ClienteIntegrationTest` | Igual que arriba. |
| Tests del frontend (unitarios, render y pantallas) | `cd frontend && npm test` | `npm install` hecho. |
| Frontend en modo watch | `cd frontend && npm run test:watch` | |
| Lint del frontend | `cd frontend && npm run lint` | |
| E2E | `cd frontend && npm run test:e2e` | Postgres de prueba, backend y frontend levantados, y Chromium instalado (`npx playwright install chromium`). Los pasos completos están en [frontend/README.md](../frontend/README.md#tests-e2e-playwright). |

### En el CI

`.github/workflows/ci.yml` corre en cada pull request y en cada push a `main`, con tres jobs:

| Job | Qué corre |
| --- | --- |
| `backend` | Java 21 (Temurin) y `./mvnw -B verify`: compila y corre todos los tests del backend. Testcontainers usa el Docker del runner. |
| `frontend` | Node 22: `npm ci`, `npm run lint`, `npm test` y `npm run build`. |
| `e2e` | Postgres 17 como servicio, backend con `java -jar` y variables solo de prueba, frontend con `npx vite --port 5173`, espera a `/actuator/health` y corre `npm run test:e2e`. Si falla, muestra los logs y sube `playwright-report/` y `test-results/` como artefacto por 7 días. |

## Datos de prueba

- **Base de los tests del backend:** cada corrida arranca un Postgres vacío con Testcontainers y Flyway aplica las migraciones V1 a V7. Los tests de un mismo contexto de Spring comparten esa base, así que cada clase limpia lo que necesita antes de cada test.
- **Categorías de ejemplo (V5, CU-13):** `V5__categorias_de_ejemplo.sql` carga dos categorías con ids fijos:
  - "Maquinaria pesada": Horómetro (`NUMERO`, h, obligatorio), Combustible (`LISTA`: Diésel, Nafta, Eléctrico) y Fecha de fabricación (`FECHA`).
  - "Climatización": Frigorías (`NUMERO`, frig/h, obligatorio), Refrigerante (`LISTA`: R-410A, R-32, R-22) y Ubicación (`TEXTO`).

  Ningún test las borra. `CategoriasDeEjemplo.java` las aparta (las deja de baja) en los tests que necesitan empezar sin categorías activas y las restaura al terminar. `CategoriasDeEjemploIntegrationTest` verifica que se pueden editar y dar de baja. `CategoriasDeEjemplo.borrarLasDemas` borra también los tipos de servicio de las categorías que no son de ejemplo (si no, la clave foránea impediría borrarlas).
- **Tipos de servicio de ejemplo (V7, CU-14):** `V7__tipos_servicio_de_ejemplo.sql` carga tres tipos con ids fijos en las categorías de ejemplo: "Mantenimiento preventivo 250 h" y "Reparación correctiva" en Maquinaria pesada, y "Mantenimiento preventivo" en Climatización (detalle en [modelo-de-datos.md](modelo-de-datos.md#datos-iniciales-v5-y-v7)). Ningún test los borra: `TiposServicioDeEjemplo.java` borra los demás tipos y restaura nombre y estado de los de ejemplo. `TipoServicioIntegrationTest` crea sus propias categorías y filtra por ellas, así que los de ejemplo no interfieren. `TiposServicioDeEjemploIntegrationTest` verifica que existen, que se pueden editar y que se pueden dar de baja, y ejecuta el SQL de V7 dentro de una transacción que se deshace para comprobar que no inserta tipos en una categoría de ejemplo dada de baja.
- **Administrador inicial:** el backend lo crea al arrancar solo si no hay ningún usuario, con `ADMIN_INICIAL_EMAIL`, `ADMIN_INICIAL_PASSWORD` y, opcional, `ADMIN_INICIAL_NOMBRE` (`fieldflow.admin-inicial.*` en `application.yml`). `AuthIntegrationTest` lo configura con propiedades de prueba y `AdminInicialTest` prueba sus reglas con dobles.
- **E2E:** usa el admin inicial (`E2E_ADMIN_EMAIL` y `E2E_ADMIN_PASSWORD`; por defecto `admin@fieldflow.local` / `admin12345`, valores solo de prueba). Los nombres de clientes y sedes llevan la hora, así que se puede repetir contra la misma base.
- **Frontend:** no usa base ni backend. La API se simula con `simularApi` y `paginar` de `src/test/apiFalsa.ts`, e IndexedDB con `fake-indexeddb` (cada test de la cola crea su propia base y la borra al final).

## Trazabilidad CU → tests

Cantidad de tests: en el backend, los que informó Surefire en la última corrida; en el frontend, los `it(`/`test(` declarados en cada archivo (conteo sobre el código, sin correr Vitest).

| CU | Backend | Frontend (Vitest) | E2E |
| --- | --- | --- | --- |
| [CU-01](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/1) Iniciar sesión | `AuthIntegrationTest` (24), `LoginRequestValidacionTest` (6), `AuthServiceTest` (3), `AdminInicialTest` (6), `SeguridadConfigTest` (5) | `LoginPage.interaccion.test.tsx` (6), `LoginPage.test.tsx` (3), `esquemaLogin.test.ts` (3), `sesion.test.ts` (5), `cierreSesion.test.ts` (5), `BotonCerrarSesion.interaccion.test.tsx` (3) | `login.spec.ts` (1); login en `clientes-sedes.spec.ts` |
| [CU-02](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/2) Clientes | `ClienteIntegrationTest` (22), `ClienteRequestValidacionTest` (18) | `ClientesPage.interaccion.test.tsx` (4), `ClientesPage.test.tsx` (4), `ClienteForm.test.tsx` (2), `esquemaCliente.test.ts` (15), `clientesApi.test.ts` (6), `ClienteDetallePage.test.tsx` (4), `ClienteDetallePage.interaccion.test.tsx` (3) | `clientes-sedes.spec.ts` (1) |
| [CU-03](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/3) Sedes | `SedeIntegrationTest` (20), `SedeRequestValidacionTest` (20) | `SedesCliente.test.tsx` (3), `SedeForm.test.tsx` (2), `esquemaSede.test.ts` (29), `sedesApi.test.ts` (6), `erroresSede.test.ts` (3); el reinicio de sedes al cambiar de cliente está en `ClienteDetallePage.interaccion.test.tsx` | `clientes-sedes.spec.ts` (mismo recorrido) |
| [CU-05](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/5) Técnicos | `TecnicoIntegrationTest` (23), `TecnicoRequestValidacionTest` (7), `TecnicoServiceTest` (4), `PaginaRequestValidacionTest` (4) | `TecnicosPage.interaccion.test.tsx` (5), `TecnicoForm.test.tsx` (2), `esquemaTecnico.test.ts` (14), `tecnicosApi.test.ts` (6) | — |
| [CU-13](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/13) Categorías | `CategoriaIntegrationTest` (41), `CategoriaRequestValidacionTest` (29), `CategoriaConcurrenciaIntegrationTest` (7), `CategoriaBloqueoIntegrationTest` (2), `CategoriasDeEjemploIntegrationTest` (1), `CategoriaServiceTest` (4) | — (pantalla pendiente: `src/features/catalogo/` está vacío) | — |
| [CU-14](https://github.com/No-Country-simulation/s-1226-equipo-17/issues/14) Tipos de servicio | `TipoServicioIntegrationTest` (49), `TipoServicioBloqueoIntegrationTest` (2), `TipoServicioCategoriaBloqueoIntegrationTest` (5), `TiposServicioDeEjemploIntegrationTest` (2), `TipoServicioServiceTest` (4) | — (pantalla pendiente) | — |

Tests transversales (no son de un solo CU):

- Backend: `OrigenSecretoFilterTest` (4, encabezado secreto de Cloudflare), `BackendApplicationTests` (1, arranque).
- Frontend: `api/errores.test.ts` (4) y `api/reintentos.test.ts` (4) para errores y reintentos de la API; `app/queryClient.interaccion.test.tsx` (2); `shared/paginacion/paginaEnRango.test.ts` (4) para volver a una página válida tras una baja; `sync/cola.test.ts` (2) para la cola local de acciones (base de CU-10 a CU-12, que están pendientes).

### Totales actuales

- **Backend:** 313 tests en 26 clases, 0 fallas, 0 errores, 0 omitidos (`cd backend && ./mvnw -q test`, sumando `target/surefire-reports/*.txt`).
- **Frontend (Vitest):** 149 tests declarados en 27 archivos (conteo sobre el código; esta cifra no sale de una corrida de `npm test`).
- **E2E:** 2 tests en 2 archivos (`frontend/e2e/`).

## Deuda conocida de tests

- **Reglas con TDD obligatorio sin tests todavía**, porque el código no existe: transiciones de estado de la OT (desde CU-06), validación al finalizar con fotos mínimas, checklist y conformidad (el servidor la repite al sincronizar, CU-12) y sincronización con idempotencia, conflicto por `version` y resultado por acción (CU-10 a CU-12). `sync/cola.test.ts` solo prueba la cola local. **Pendiente.**
- **Criterios que esperan a las OT** (excluidos a propósito, lo dice el encabezado de cada clase):
  - CU-02: `CLIENTE_CON_OT_ABIERTAS` y la consulta de OT de un cliente dado de baja (esperan a CU-06).
  - CU-03: `SEDE_CON_OT_ABIERTAS` (espera a CU-04 y CU-06).
  - CU-05: `TECNICO_CON_OT_ABIERTAS` y la asignación (esperan a CU-06).
  - CU-13: lo que depende de equipos (`CATEGORIA_CON_EQUIPOS`, valores guardados en equipos, "no se ofrece al crear equipos", CU-04) y de OT (checklist y fotos mínimas, CU-14).
  - CU-14: "las OT abiertas conservan su checklist anterior y las que se creen incluyen el ítem nuevo" y "crear una OT con un tipo dado de baja da `409 TIPO_SERVICIO_INACTIVO`" (esperan a CU-06). De los dos se prueba la parte que ya existe: editar reemplaza la lista y el tipo dado de baja no aparece en la lista por defecto.
- **CU-13 y CU-14 sin tests de frontend:** las pantallas de categorías y de tipos de servicio todavía no existen. **Pendiente.**
- **E2E acotado:** cubre solo CU-01, CU-02 y CU-03, en Chromium. No hay recorrido E2E de técnicos (CU-05), de categorías (CU-13) ni de tipos de servicio (CU-14), ni de la PWA del técnico (pendiente hasta CU-10 y CU-11).
- **Sin medición de cobertura:** no hay JaCoCo en `pom.xml` ni cobertura configurada en Vitest.
- **Pantallas probadas a mano:** lo que no tiene test de pantalla se prueba a mano, como pide `CLAUDE.md`.
