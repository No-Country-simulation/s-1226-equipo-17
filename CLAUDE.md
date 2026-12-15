# CLAUDE.md — FieldFlow

Guía para que Claude Code (y cualquier persona nueva) entienda el proyecto antes de tocar código.

## Fuente de verdad
- **Los issues del repo (CU-01 a CU-14)** definen cada caso de uso: datos de entrada, reglas, endpoints, respuestas, errores, mensajes y criterios de aceptación. Antes de implementar algo, leer el issue completo y respetarlo al pie de la letra: rutas, nombres de campos, códigos de error y textos de los mensajes.
- Lo marcado **(propuesta)** en un issue todavía puede cambiar. Si una tarea depende de eso, señalarlo.
- Los identificadores RF y RN remiten a la página "Requerimientos funcionales y no funcionales" de la wiki.
- Tablero del proyecto: GitHub Projects "FieldFlow" (No-Country-simulation, proyecto 605).
- Si este archivo y un issue no coinciden, manda el issue. En ese caso, avisar para actualizar este archivo.

## Qué es
FieldFlow es un sistema de gestión de servicios técnicos en campo (simulación laboral de No Country, 5 semanas).

**Problema:** la empresa no puede reconstruir qué pasó con cada trabajo, porque la información queda repartida y la evidencia se pierde o se asocia mal.

**Objetivo:** que en el detalle de una OT se vea, en una sola pantalla, el cliente, la sede, el equipo, el técnico, el estado, el checklist, las fotos, las observaciones, la conformidad, la línea de estados y el historial del equipo (CU-08).

## Actores
- **Administrador (`ADMIN`):** usa la web de escritorio. Configura categorías y tipos de servicio, carga clientes, sedes, equipos y técnicos, crea y asigna OT y las consulta.
- **Técnico (`TECNICO`):** usa la PWA en el celular. Descarga sus OT, las ejecuta sin conexión y sincroniza.
- **El cliente no es usuario del sistema.** Su conformidad se registra en el celular del técnico.

## Stack
- **Backend:** Java 21 y Spring Boot 4 (Maven): Spring Web, Spring Data JPA, Validation, Spring Security con JWT, Actuator (health check), Flyway para las migraciones y springdoc-openapi 3.x (Swagger) para documentar la API.
- **Base de datos:** PostgreSQL. Los datos variables (atributos de la categoría y respuestas del checklist) van en columnas `JSONB`.
- **Frontend:** una sola app en React 19 con Vite y TypeScript, armada como **PWA** (`vite-plugin-pwa`). Lint con oxlint. Usa React Router, TanStack Query para los datos del admin, react-hook-form con zod para los formularios y **Dexie** (IndexedDB) para trabajar sin conexión.
- **Fotos:** en Cloudflare R2, nunca en la base. La base guarda solo sus datos: OT, momento `ANTES` o `DESPUES`, clave en R2 y fecha.
- **Tests:** JUnit 5 y Spring Boot Test con Testcontainers (Postgres real) en el backend, y Vitest en el frontend.
- **Autenticación:** token JWT con expiración. El token dura 12 horas (propuesta, CU-01).

## Estructura y comandos
Estructura del repo:

```
backend/     API en Spring Boot
frontend/    app React (admin y PWA del técnico)
docs/        wireframes y documentación
docker-compose.yml   Postgres para desarrollo local
.env.example         variables de entorno del backend
.github/workflows/   CI: build, lint y tests de backend y frontend en cada PR
```

Comandos:

| Qué | Comando |
| --- | --- |
| Levantar Postgres local | `docker compose up -d` |
| Backend | `cd backend && ./mvnw spring-boot:run` |
| Tests del backend | `cd backend && ./mvnw test` |
| Frontend | `cd frontend && npm install && npm run dev` |
| Tests del frontend | `cd frontend && npm test` |
| Lint del frontend | `cd frontend && npm run lint` |

## Arquitectura

### Backend: monolito modular
Paquetes por dominio, no por capa técnica. Dentro de cada módulo: `controller` → `service` → `repository`, con DTOs.

```
com.fieldflow
├── auth/        login, JWT, usuarios
├── clientes/    clientes y sedes
├── equipos/
├── catalogo/    categorías y tipos de servicio
├── ordenes/     OT, asignación, estados, checklist, observaciones, conformidad
├── evidencia/   fotos (URLs firmadas de R2)
├── sync/        recepción de acciones del celular
└── comun/       errores, seguridad, configuración
```

- **Controllers finos:** reciben, validan y delegan. Las reglas de negocio van en el service o en la entidad.
- **Reglas en un solo lugar:** por ejemplo, `orden.finalizar()` verifica fotos, checklist y conformidad. No se repiten chequeos en varios archivos.
- **DTOs en la API:** nunca se exponen entidades de JPA. Nombres: `CrearOrdenRequest`, `OrdenResponse`.
- **Errores:** `comun/error/ManejadorErrores` produce siempre el formato `{ codigo, mensaje, campos }`. Para una regla de negocio se lanza `NegocioException(status, codigo, mensaje)` con el código y el mensaje del issue.
- **Concurrencia:** la entidad `OrdenTrabajo` usa `@Version`, que se expone como `version` en la API.
- **Migraciones:** la base cambia solo con scripts de Flyway (`V1__crear_tablas_base.sql`, `V2__...`). Nunca editar una migración ya mergeada: se agrega una nueva.
- **No usar** puertos y adaptadores ni separar el modelo de dominio de JPA. Para este alcance suma código sin aportar.

### Frontend: organizado por funcionalidad
Un solo login. Según el rol, redirige a `/admin` (escritorio) o a `/tecnico` (celular).

```
src/
├── app/          rutas, protección por rol, layouts
├── features/
│   ├── auth/
│   ├── ordenes/      admin: listado, detalle, crear OT, asignar
│   ├── clientes/     admin: clientes, sedes, equipos, historial
│   ├── catalogo/     admin: categorías y tipos de servicio
│   ├── tecnicos/     admin
│   ├── mis-ot/       técnico
│   └── ejecucion/    técnico: asistente de 7 pasos y fotos
├── sync/         cola de acciones, envío y resultados
├── db/           esquema de IndexedDB (Dexie)
├── api/          cliente HTTP: base URL, token, errores
└── shared/       componentes, hooks y utilidades comunes
```

- **Admin (siempre con conexión):** las pantallas usan TanStack Query contra la API.
- **Técnico:** las pantallas leen y escriben **solo en IndexedDB**, nunca directo en la API. El módulo `sync/` es el único que habla con el servidor: descarga las OT y sube la cola de acciones.
- **Service worker:** guarda la app (HTML, JS, CSS, íconos) para que abra sin señal. Los datos no los guarda el service worker, sino IndexedDB.
- **Validaciones:** el front repite las reglas con zod para avisar antes de enviar, pero el backend siempre tiene la última palabra.
- **Componentes compartidos:** algo pasa a `shared/` solo cuando lo usan dos funcionalidades o más.

## Tests
- **TDD obligatorio en las reglas críticas:**
  - transiciones de estado de la OT y las que no se permiten (por ejemplo, reasignar una OT en ejecución);
  - validación al finalizar: fotos mínimas, checklist sin responder y conformidad;
  - sincronización: idempotencia, conflicto por `version` y resultado por acción.
- **Integración:** unos pocos tests con Testcontainers por endpoint importante (crear OT, finalizar OT, sync).
- **CRUD e interfaz:** no se exige TDD. Las pantallas se prueban a mano.
- **Frontend:** Vitest para la cola de sincronización.
- **Criterios de aceptación:** cada criterio del issue se convierte en al menos un test.

## Convenciones de código
- **Idioma:** el dominio va en español, como en los issues (`ordenes`, `tecnico`, `sede`). Los términos técnicos van en inglés (`Controller`, `Service`, `Repository`, `Dto`). Ejemplo: `OrdenService.crearOrden()`.
- **Java:**

  | Qué | Formato | Ejemplo |
  | --- | --- | --- |
  | Clases | PascalCase | `OrdenTrabajo`, `OrdenController` |
  | Métodos y variables | camelCase | `fechaProgramada`, `asignarTecnico()` |
  | Constantes y enums | UPPER_SNAKE_CASE | `EN_EJECUCION`, `SI_NO` |
  | Paquetes | minúscula, por dominio | `com.fieldflow.ordenes` |

- **Base de datos:** snake_case. Tablas en plural (`ordenes_trabajo`, `tipos_servicio`) y columnas en singular (`fecha_programada`, `tecnico_id`).
- **API:** rutas en plural y kebab-case (`/api/ordenes`, `/api/tipos-servicio`). JSON en camelCase.
- **React:** componentes en PascalCase, uno por archivo (`MisOt.tsx`). Los hooks empiezan con `use` (`useSincronizacion`). Variables y funciones en camelCase.

## Despliegue y seguridad

| Parte | Servicio |
| --- | --- |
| Backend | Railway |
| Base de datos | Neon (PostgreSQL) |
| Frontend | Cloudflare Pages |
| Fotos | Cloudflare R2 |

- **Arranques en frío:** en los planes gratuitos, Railway duerme el servicio tras unos minutos sin tráfico y Neon apaga la base a los 5 minutos. El primer pedido después de un rato tarda más. No es un error.
- **Memoria:** el plan gratuito de Railway da poca RAM. Limitar la JVM (por ejemplo, `-XX:MaxRAMPercentage=75`) y no cargar dependencias innecesarias.
- **Conexión a Neon:** usar SSL (`sslmode=require`) y un pool chico de Hikari, porque la base puede estar suspendida.
- **Fotos con R2:** el backend genera una **URL firmada** de corta duración y el celular sube la foto directo a R2. Las credenciales de R2 viven solo en el backend.
- **Protección de la API:**
  - La protección real es el **JWT**: sin token válido no se accede a nada, salvo el login.
  - **Ninguna regla garantiza que los pedidos vengan solo del frontend**, porque `Origin` y CORS se pueden imitar fuera del navegador. CORS se configura igual, permitiendo solo el dominio del front.
  - Para que Cloudflare filtre la API, esta necesita un **dominio propio con el proxy de Cloudflare activado**. En Railway, eso requiere el plan Hobby (decisión pendiente del equipo).
  - Cloudflare agrega un **encabezado secreto** con una Transform Rule, y un filtro de Spring rechaza los pedidos que no lo traen. Así se bloquea a quien llame directo a Railway.
  - **Rate limiting** en Cloudflare para `/api/auth/login` y para la API en general.
  - **Turnstile** en el login.
  - **No aplicar desafíos de bots** (Bot Fight Mode, desafíos de JS) a `/api`: bloquearían la sincronización de la PWA, que envía pedidos en segundo plano. Los desafíos van solo en el front.
- **Variables de entorno:** URL y credenciales de la base, secreto del JWT, credenciales de R2, encabezado secreto de Cloudflare y dominio permitido en CORS. Nunca van en el repo.

## Modelo de dominio
- **Jerarquía:** `Cliente` 1─N `Sede` 1─N `Equipo`.
- **Equipos y categorías:** cada `Equipo` pertenece a una `Categoria`, y la categoría define los **datos del equipo** (atributos dinámicos de tipo `TEXTO`, `NUMERO`, `FECHA` o `LISTA`).
- **Tipos de servicio:** cada `TipoServicio` pertenece a una categoría y trae su plantilla de checklist (ítems `SI_NO`, `OPCION`, `NUMERO` o `TEXTO`) y la cantidad mínima de fotos de antes y de después.
- **Órdenes de trabajo:** la `OrdenTrabajo` (OT) tiene un número correlativo. Al crearse, **copia** los ítems y las fotos mínimas del tipo de servicio, así que si la plantilla cambia después, las OT ya creadas no cambian.
- **Contenido de la OT:** checklist con respuestas, fotos (`ANTES` o `DESPUES`), observaciones, conformidad (`nombre` **o** `motivoAusencia`, nunca los dos) y eventos de estado.
- **Estados:** `PENDIENTE` → `ASIGNADA` → `EN_EJECUCION` → `FINALIZADA`.
- **Usuarios:** tienen rol `ADMIN` o `TECNICO`. El login es por email, que no distingue mayúsculas. La contraseña se guarda con hash y nunca se devuelve.

## Convenciones de la API (valen para todos los casos de uso)
- **Identificadores:** son UUID.
- **Fechas:** las fechas van como `AAAA-MM-DD` y las fechas con hora en ISO-8601 UTC.
- **Listas paginadas:** se piden con `?pagina=0&tamano=20`, con `tamano` entre 1 y 100. Responden `{ contenido, pagina, tamano, totalElementos, totalPaginas }`. El parámetro `texto` busca sin distinguir mayúsculas, y `activo` vale `true` por defecto.
- **Crear:** responde `201 Created` con el encabezado `Location` y el recurso creado.
- **Editar:** usa `PUT` y reemplaza todos los campos.
- **Dar de baja:** es siempre una **baja lógica** con `DELETE`, que responde `204` aunque el recurso ya estuviera dado de baja. No se puede dar de baja algo que tenga OT sin finalizar (`409 ..._CON_OT_ABIERTAS`).
- **Errores:** usan la forma `{ "codigo", "mensaje", "campos" }`. `campos` indica el campo con problemas, por ejemplo `atributos.{id}` o `items[n].texto`.
- **Errores comunes:**

  | Código HTTP | Código de error | Mensaje |
  | --- | --- | --- |
  | `400` | `VALIDACION` | El de cada campo, según el issue |
  | `401` | `NO_AUTENTICADO` | "Tu sesión no es válida o venció." |
  | `403` | `SIN_PERMISO` | "No tienes permiso para esta acción." |
  | `404` | `<ENTIDAD>_NO_ENCONTRADO/A` | El que defina el issue |
  | `409` | Según la regla de negocio | El que defina el issue |
  | `500` | `ERROR_INTERNO` | "Ocurrió un error inesperado. Intenta nuevamente." |

- **Permisos por rol:** las rutas de administración responden `403` a un técnico. Las rutas `/api/mis-ordenes/...` responden `403` a un administrador.
- **Concurrencia:** las OT llevan `version`. Al editar se envía la versión que se tenía al abrir y, si no coincide, el servidor responde `409 CONFLICTO_VERSION`.
- **Mensajes al usuario:** se escriben exactamente como figuran en el issue, en español neutro ("Intenta", "No tienes").

## Trabajo sin conexión (CU-10, CU-11, CU-12)
- **Iniciar sesión:** requiere conexión. Lo ya descargado se puede usar sin señal.
- **Ejecutar una OT:** todo pasa en el celular. Cada cambio se guarda al momento, y si se cierra la app, al volver se retoma en el mismo paso.
- **Identificadores y horas:** las fotos llevan un UUID generado en el celular. Las horas (`ocurridoEn`, `respondidoEn`, `capturadaEn`, `finalizadaEn`) son las del celular.
- **Orden de envío por OT, siempre igual:** 1) inicio, 2) respuestas, 3) observaciones, 4) fotos, 5) finalización. Si un paso falla, no se envían los siguientes de esa OT. Las OT se envían de la más antigua a la más reciente.
- **Envíos repetidos:** todos los envíos son **idempotentes**. Repetirlos no duplica ni cambia nada.
- **Evidencia mínima (RN-01):** el servidor vuelve a validarla al finalizar y, si falta algo, responde `409 EVIDENCIA_INCOMPLETA` con la lista `faltantes`.
- **Estados locales de cada OT:** "Pendiente de subir", "Sincronizada", "Con conflicto" y "Con error". Ante un `401` la app pausa los envíos y pide iniciar sesión, **sin borrar nada**. Ante un `403 ORDEN_NO_ASIGNADA` marca la OT con conflicto y conserva la evidencia.
- **Fotos:** se guardan en JPEG, comprimidas en el celular a un máximo de 1 MB y 1600 px, con un tope de 10 por momento (propuesta). Se suben a R2 después de los datos de la OT.

## Pantallas (según los issues)
- **Login:** email y contraseña, con el botón "Ingresar". El `ADMIN` va al listado de OT y el `TECNICO` a "Mis OT".
- **Crear OT:** asistente de **3 pasos**: equipo (cliente → sede → equipo), servicio (tipo, fecha e instrucciones) y técnico opcional con resumen.
- **Ejecutar OT:** asistente de **7 pasos**: inicio → fotos de antes → checklist → fotos de después → observaciones (opciones frecuentes más texto) → conformidad → resumen y cierre.
- **Wireframes de referencia:** están en `docs/wireframes-fieldflow/wireframes/` (empezar por `index.html`) y son de baja fidelidad. Cada pantalla indica el CU del que sale. Si un wireframe no coincide con un issue, manda el issue.
- **Propuestas:** `docs/wireframes-fieldflow/propuestas/` tiene ideas que no están en ningún issue (despacho, QR, notas de voz, firma, etc.). No implementarlas salvo que se cree un issue para eso.
- **Colores y tipografía:** todavía no están definidos. Usar escala de grises y concentrar los valores en un solo archivo de tokens.
- **Uso con guantes:** todo lo que se toca en la PWA mide como mínimo 48 px, y las respuestas del checklist son botones grandes. Los estados se muestran con texto, no solo con color.

## Forma de trabajo
- **Ramas:** una por issue, con el formato `tipo/cu-XX-descripcion-corta` (`feature/cu-06-crear-ot`, `fix/cu-12-duplicados-sync`, `docs/wireframes`). Salen de `main` y vuelven por PR.
- **Commits:** Conventional Commits, en español, en imperativo y con el issue al final: `feat: agregar asistente de creación de OT (#6)`. Tipos: `feat`, `fix`, `docs`, `refactor`, `test`, `chore`.
- **Pull requests:** al menos 1 aprobación de otra persona y nadie pushea directo a `main`. Se mergean con *Squash and merge*. La descripción dice qué hace, cómo probarlo y qué issue cierra (`Closes #N`). Se vinculan al Project de FieldFlow.
- **Tareas del issue:** las de backend, frontend y pruebas se marcan en el PR.
- **Secretos:** nunca van en el repo. Se manejan con variables de entorno y `.env` en `.gitignore`.

## Al trabajar en este repo, Claude debe
- Leer el issue completo antes de proponer código, y no inventar rutas, campos ni mensajes que no estén ahí.
- Preguntar antes de agregar algo que no pide ningún issue, o una dependencia que no esté en el stack.
- Escribir primero el test en las reglas críticas (sección Tests) y respetar la estructura por módulos.
- Señalar las contradicciones entre issues, o entre un issue y este archivo, en lugar de resolverlas por su cuenta.
