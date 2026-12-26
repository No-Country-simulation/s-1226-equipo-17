# Documentación de FieldFlow

Índice de la documentación del proyecto. Para levantarlo en local y los comandos, ver el [README raíz](../README.md).

## Documentos

| Documento | Qué cuenta |
| --- | --- |
| [Alcance](alcance.md) | Qué entra en el MVP, qué es propuesta, estado de cada caso de uso y decisiones de producto |
| [Plan de pruebas](plan-de-pruebas.md) | Niveles de prueba, reglas con TDD obligatorio, cómo correr cada nivel y trazabilidad CU → tests |
| [Arquitectura](arquitectura.md) | Contexto y contenedores, módulos del backend y del frontend, autenticación, errores, paginación y flujo sin conexión |
| [Modelo de datos](modelo-de-datos.md) | Tablas reales de las migraciones de Flyway, con su diagrama y lo que falta |
| [Decisiones de arquitectura (ADR)](#decisiones-de-arquitectura-adr) | Una decisión por archivo: contexto, decisión, alternativas y consecuencias |
| [Wireframes](wireframes-fieldflow/index.html) | Pantallas de baja fidelidad del MVP (`wireframes/`) y propuestas fuera de los issues (`propuestas/`). Abrir `index.html` en el navegador |

## Decisiones de arquitectura (ADR)

Cada ADR está en [adr/](adr/). El estado sale del campo `status` de cada archivo.

| ADR | Título | Estado |
| --- | --- | --- |
| [0001](adr/0001-monolito-modular.md) | Backend como monolito modular, paquetes por dominio | Vigente |
| [0002](adr/0002-jwt-con-resource-server-y-admin-inicial.md) | JWT con el resource server de Spring Security y administrador inicial por variables | Vigente |
| [0003](adr/0003-paginacion-y-errores-comunes.md) | Paginación y formato de errores comunes a toda la API | Vigente |
| [0004](adr/0004-categorias-con-datos-dinamicos.md) | Categorías con datos de equipo dinámicos (JSONB, bloqueo pesimista y reutilización en reintentos) | Vigente |
| [0005](adr/0005-trabajo-sin-conexion-con-indexeddb.md) | Trabajo sin conexión con IndexedDB (Dexie) y una cola de acciones | Vigente |
| [0006](adr/0006-tests-de-pantalla-y-e2e.md) | Tests de pantalla con Testing Library y E2E con Playwright | Vigente |
| [0007](adr/0007-fotos-subidas-al-backend.md) | Fotos subidas al backend, con el almacenamiento detrás de una interfaz (disco local y después R2) | Vigente |
| [0008](adr/0008-checklist-de-tipos-de-servicio-en-jsonb.md) | Plantilla de checklist de los tipos de servicio en una lista JSONB | Vigente |

Otras fuentes:

- [CLAUDE.md](../CLAUDE.md): guía de trabajo, stack y convenciones de código y de API.
- [frontend/README.md](../frontend/README.md) y [backend/README.md](../backend/README.md): detalles de cada parte.
- Los [issues del repo](https://github.com/No-Country-simulation/s-1226-equipo-17/issues): la especificación de cada caso de uso.

## Documentación como código

- La documentación vive en el repo, en Markdown, y se revisa en los PR como el código.
- **Se actualiza en el mismo PR que cambia el comportamiento.** Un PR que agrega un endpoint, una tabla, una pantalla, un comando o una decisión actualiza en ese mismo PR el documento que lo describe (alcance, arquitectura, modelo de datos, plan de pruebas o un ADR nuevo).
- **No se duplican los issues.** Los issues definen cada caso de uso (datos, reglas, endpoints, mensajes y criterios de aceptación). Acá se enlazan (`https://github.com/No-Country-simulation/s-1226-equipo-17/issues/N`) y se cuenta lo que ellos no cuentan: cómo encaja todo, qué está hecho y por qué se decidió así.
- **Solo se describe lo que existe en el código o lo que está decidido.** Lo que falta se marca como "pendiente" con su CU. No se documentan endpoints, tablas ni comandos que no existan.
- **Si un documento y un issue no coinciden, manda el issue**, y se corrige el documento.
- Los diagramas van en [Mermaid](https://mermaid.js.org/) dentro del Markdown, que GitHub dibuja solo.
- Una decisión de arquitectura nueva se registra como ADR en `adr/`, con el número siguiente.
