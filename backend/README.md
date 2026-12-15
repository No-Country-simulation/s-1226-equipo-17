# FieldFlow · Backend

API REST en Spring Boot (Java 21). Arquitectura y convenciones: ver `CLAUDE.md` en la raíz del repo.

```bash
docker compose up -d        # desde la raíz: levanta Postgres
./mvnw spring-boot:run      # http://localhost:8080
./mvnw test                 # tests (los de integración usan Docker)
```

- Health check: `GET /actuator/health`
- Swagger: `http://localhost:8080/swagger-ui.html`

## Estructura

```
com.fieldflow
├── auth/        login, JWT, usuarios (CU-01)
├── clientes/    clientes y sedes (CU-02, CU-03)
├── equipos/     equipos e historial (CU-04, CU-09)
├── catalogo/    categorías y tipos de servicio (CU-13, CU-14)
├── ordenes/     OT (CU-06, CU-07, CU-08, CU-11)
├── evidencia/   fotos en R2 (CU-11)
├── sync/        acciones sin conexión (CU-10, CU-12)
└── comun/       errores, seguridad y configuración
```

Dentro de cada módulo: `controller` → `service` → `repository`, con DTOs.

## Ya resuelto en `comun/`

- **Errores:** `ManejadorErrores` devuelve siempre `{ codigo, mensaje, campos }`. Para una regla de negocio, lanzar `NegocioException(HttpStatus.CONFLICT, "CODIGO", "Mensaje del issue")`.
- **Seguridad:** API sin estado. Son públicos `/api/auth/**`, el health check y Swagger; el resto pide token. El filtro del JWT se agrega en CU-01.
- **CORS:** solo los dominios de `CORS_ORIGENES`.
- **Encabezado de Cloudflare:** si `CLOUDFLARE_SECRETO` tiene valor, se rechaza todo pedido que no lo traiga (salvo el health check).

## Migraciones

Van en `src/main/resources/db/migration` con el formato `V1__descripcion.sql`. Nunca editar una migración ya mergeada: se agrega una nueva. La primera llega con CU-01 (tabla de usuarios).
