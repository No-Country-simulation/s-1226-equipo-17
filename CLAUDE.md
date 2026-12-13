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
- **Backend:** API REST. *(Completar con el lenguaje y el framework que defina el equipo.)*
- **Frontend:** web para el administrador y **PWA** para el técnico, con almacenamiento local para trabajar sin conexión. *(Completar con el framework y la librería de almacenamiento.)*
- **Autenticación:** token con expiración. El token dura 12 horas (propuesta, CU-01).

## Estructura y comandos
*(Completar cuando exista el código: carpetas, cómo levantar el backend y el frontend, cómo correr los tests.)*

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
- **Fotos:** se guardan en JPEG, comprimidas en el celular a un máximo de 1 MB y 1600 px, con un tope de 10 por momento (propuesta).

## Pantallas (según los issues)
- **Login:** email y contraseña, con el botón "Ingresar". El `ADMIN` va al listado de OT y el `TECNICO` a "Mis OT".
- **Crear OT:** asistente de **3 pasos**: equipo (cliente → sede → equipo), servicio (tipo, fecha e instrucciones) y técnico opcional con resumen.
- **Ejecutar OT:** asistente de **7 pasos**: inicio → fotos de antes → checklist → fotos de después → observaciones (opciones frecuentes más texto) → conformidad → resumen y cierre.
- **Wireframes de referencia:** están en `docs/wireframes-fieldflow/wireframes/` (empezar por `index.html`) y son de baja fidelidad. Cada pantalla indica el CU del que sale. Si un wireframe no coincide con un issue, manda el issue.
- **Propuestas:** `docs/wireframes-fieldflow/propuestas/` tiene ideas que no están en ningún issue (despacho, QR, notas de voz, firma, etc.). No implementarlas salvo que se cree un issue para eso.
- **Colores y tipografía:** todavía no están definidos. Usar escala de grises y concentrar los valores en un solo archivo de tokens.
- **Uso con guantes:** todo lo que se toca en la PWA mide como mínimo 48 px, y las respuestas del checklist son botones grandes. Los estados se muestran con texto, no solo con color.

## Forma de trabajo
- **Un issue por rama:** `feature/cu-XX-descripcion-corta`. El PR enlaza el issue (`Closes #N`) y lo revisa otra persona del equipo.
- **Commits:** en formato Conventional Commits (`feat:`, `fix:`, `test:`, `docs:`, `refactor:`).
- **Criterios de aceptación:** cada criterio del issue se convierte en al menos una prueba. Las tareas del issue (backend, frontend, pruebas) se marcan en el PR.
- **Secretos:** nunca van en el repo. Se manejan con variables de entorno y `.env` en `.gitignore`.

## Al trabajar en este repo, Claude debe
- Leer el issue completo antes de proponer código, y no inventar rutas, campos ni mensajes que no estén ahí.
- Preguntar antes de agregar algo que no pide ningún issue.
- Señalar las contradicciones entre issues, o entre un issue y este archivo, en lugar de resolverlas por su cuenta.
