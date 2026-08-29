# order-service

Microservicio de gestion de ordenes de transporte. Este repositorio contiene por ahora el
proyecto base: configuracion de MySQL, seguridad con JWT, manejo de errores, documentacion
OpenAPI y la estructura de paquetes sobre la que se construira la funcionalidad.

## Stack

| Componente | Version |
|---|---|
| Java | 21 |
| Spring Boot | 3.5.10 |
| MySQL | 8.0 |
| Maven | 3.9+ |
| springdoc-openapi | 2.8.6 |
| MapStruct | 1.6.3 |
| jjwt | 0.12.6 |

## Estructura

```
src/main/java/com/movilidad/transport/order
├── OrderServiceApplication.java
├── config          # SecurityConfig, OpenApiConfig, filtro de correlacion
├── controller      # endpoints REST
├── dto             # contratos de entrada/salida con validaciones
├── entity          # Order, OrderStatus y la base auditada (createdAt/updatedAt)
├── exception       # ApiError, excepciones de negocio y @RestControllerAdvice
├── mapper          # OrderMapper (MapStruct) y su configuracion comun
├── repository      # repositorios Spring Data JPA
├── security        # JwtService, filtro de autenticacion y handlers 401/403
└── service         # logica de negocio
```

## Requisitos previos

- JDK 21
- Maven 3.9 o superior
- MySQL 8 en ejecucion, o Docker para levantarlo con el compose incluido

## Base de datos

Crear el esquema y el usuario antes del primer arranque:

```sql
CREATE DATABASE transport_orders CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'transport'@'%' IDENTIFIED BY 'transport';
GRANT ALL PRIVILEGES ON transport_orders.* TO 'transport'@'%';
FLUSH PRIVILEGES;
```

Las tablas se generan con `spring.jpa.hibernate.ddl-auto=update` mientras el modelo esta en
construccion. En un entorno productivo se cambia a `validate` y el esquema se versiona aparte.

## Ejecutar en local

```bash
mvn clean spring-boot:run
```

El servicio queda en `http://localhost:8081`.

Si MySQL se levanto con el `docker-compose.yml` de este modulo, el puerto publicado es el 3307:

```bash
# Windows PowerShell
$env:DB_PORT="3307"; mvn spring-boot:run

# Linux / macOS
DB_PORT=3307 mvn spring-boot:run
```

## Ejecutar con Docker

Solo la imagen del servicio:

```bash
docker build -t order-service:1.0.0 .
docker run --rm -p 8081:8081 \
  -e DB_HOST=host.docker.internal \
  -e DB_USER=transport \
  -e DB_PASSWORD=transport \
  order-service:1.0.0
```

Servicio y base de datos juntos:

```bash
docker compose up --build
docker compose down -v   # detener y borrar el volumen de datos
```

## Pruebas

```bash
mvn test
```

Las pruebas usan H2 en memoria mediante el perfil `test`, no requieren MySQL.

## Documentacion de la API

- Swagger UI: http://localhost:8081/swagger-ui.html
- OpenAPI JSON: http://localhost:8081/v3/api-docs

## Seguridad

La API es stateless y espera un bearer token JWT (HS256) emitido por el `auth-service`,
con el claim `roles` y el issuer configurado en `security.jwt.issuer`.

Rutas publicas: `/actuator/health`, `/actuator/info`, `/swagger-ui/**` y `/v3/api-docs/**`.
El resto de `/actuator/**` requiere rol `ADMIN`; cualquier otra ruta requiere un token valido.

Las respuestas de error comparten el mismo formato:

```json
{
  "timestamp": "2026-08-27T15:32:10.114Z",
  "status": 400,
  "error": "Bad Request",
  "code": "VALIDATION_ERROR",
  "message": "La peticion contiene campos invalidos",
  "path": "/api/orders",
  "correlationId": "6f1c9a12-5d0e-4e7a-9a02-2d3f0f6a11bc",
  "violations": [
    { "field": "origin", "message": "El origen es obligatorio", "rejectedValue": "" }
  ]
}
```

`violations` solo aparece en los errores de validacion. El `correlationId` es el mismo que viaja
en la cabecera `X-Correlation-Id` y en los logs, asi que sirve para rastrear el error completo.

### Catalogo de codigos internos

| `code` | HTTP | Cuando ocurre |
|---|---|---|
| `ORDER_NOT_FOUND` | 404 | El UUID no corresponde a ninguna orden |
| `INVALID_STATUS_TRANSITION` | 409 | El estado actual no admite el estado solicitado |
| `VALIDATION_ERROR` | 400 | Campos o parametros que incumplen las restricciones |
| `INVALID_UUID` | 400 | Identificador mal formado en la ruta o en el cuerpo |
| `INVALID_ENUM_VALUE` | 400 | Estado inexistente; el mensaje lista los validos |
| `MALFORMED_REQUEST` | 400 | JSON que no se puede interpretar |
| `MISSING_PARAMETER` | 400 | Falta un parametro obligatorio |
| `UNAUTHORIZED` | 401 | Falta el token o no es valido |
| `FORBIDDEN` | 403 | El token no tiene los permisos requeridos |
| `ENDPOINT_NOT_FOUND` | 404 | La ruta no existe |
| `METHOD_NOT_ALLOWED` | 405 | Verbo HTTP no soportado por el recurso |
| `UNSUPPORTED_MEDIA_TYPE` | 415 | Content-Type no soportado |
| `DATA_INTEGRITY_VIOLATION` | 409 | La operacion viola una restriccion de la base |
| `INTERNAL_ERROR` | 500 | Error no controlado; el detalle queda en el log |

## Variables de entorno

| Variable | Valor por defecto | Descripcion |
|---|---|---|
| `SERVER_PORT` | `8081` | Puerto HTTP |
| `SPRING_PROFILES_ACTIVE` | (ninguno) | `docker` baja el detalle del log y marca el entorno |
| `LOG_STRUCTURED_FORMAT` | `ecs` | Formato del log JSON: `ecs`, `logstash` o `gelf` |
| `ENVIRONMENT` | `local` | Valor del campo `service.environment` del log |
| `DB_HOST` / `DB_PORT` | `localhost` / `3306` | Servidor MySQL |
| `DB_NAME` | `transport_orders` | Esquema |
| `DB_USER` / `DB_PASSWORD` | `transport` / `transport` | Credenciales |
| `JPA_DDL_AUTO` | `update` | Estrategia de esquema de Hibernate |
| `JWT_SECRET` | clave de desarrollo | Clave HMAC, minimo 32 caracteres |
| `JWT_ISSUER` | `transport-api` | Emisor esperado del token |
| `JWT_EXPIRATION` | `1h` | Vigencia del token emitido |
| `LOG_LEVEL_APP` | `DEBUG` (`INFO` en docker) | Nivel de log del paquete de la aplicacion |

## Observabilidad

- Cada peticion recibe o propaga la cabecera `X-Correlation-Id`, que viaja en el MDC y aparece
  en todas las lineas de log de esa peticion y en el cuerpo de los errores.
- El log sale en JSON (formato ECS) por la salida estandar en todos los perfiles, y cada peticion
  atendida deja una linea con metodo, ruta, endpoint, estado y duracion. El detalle esta en el
  [README del conjunto](../README.md#observabilidad).
- Actuator expone `health`, `info`, `metrics` y `prometheus`.

## Modelo

La tabla se llama `orders` porque `ORDER` es palabra reservada en MySQL. El id es un UUID
generado por Hibernate y almacenado como `char(36)`.

| Columna | Tipo | Notas |
|---|---|---|
| `id` | `char(36)` | UUID, clave primaria |
| `status` | `varchar(20)` | enum como texto, indexado |
| `origin` | `varchar(150)` | indexado |
| `destination` | `varchar(150)` | indexado |
| `created_at` | `datetime(6)` | auditoria de Spring Data, indexado |
| `updated_at` | `datetime(6)` | auditoria de Spring Data |

Flujo de estados permitido:

```
CREATED ──▶ IN_TRANSIT ──▶ DELIVERED
   │             │
   └─────────────┴────────▶ CANCELLED
```

`DELIVERED` y `CANCELLED` son finales. La regla vive en `OrderStatus` y la aplica
`Order.changeStatusTo(...)`, que lanza `InvalidStatusTransitionException` (HTTP 409) cuando la
transicion no esta permitida.

## Busqueda de ordenes

El listado combina criterios opcionales mediante `Specification`. Los campos nulos no agregan
condiciones, asi que cualquier combinacion es valida:

| Criterio | Comparacion |
|---|---|
| `status` | igualdad exacta |
| `createdFrom` / `createdTo` | rango sobre `createdAt` en UTC, inclusivo en ambos extremos |
| `origin` | coincidencia parcial, sin distinguir mayusculas |
| `destination` | coincidencia parcial, sin distinguir mayusculas |

Los `%` y `_` que teclee el usuario se escapan, de modo que se buscan como texto literal y no
como comodines. El resultado es paginado (`Pageable`).

## Endpoints

Todos requieren el bearer token.

| Metodo | Ruta | Respuesta | Descripcion |
|---|---|---|---|
| `POST` | `/api/orders` | 201 + `Location` | Crea la orden en estado `CREATED` |
| `GET` | `/api/orders/{id}` | 200 | Consulta por UUID |
| `GET` | `/api/orders` | 200 | Listado paginado con filtros opcionales |
| `PATCH` | `/api/orders/{id}/status` | 200 | Cambia el estado validando el flujo |

Ejemplos:

```bash
TOKEN=...

curl -X POST http://localhost:8081/api/orders \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"origin":"Av. Insurgentes Sur 1602, CDMX","destination":"Naucalpan, Edo. Mex."}'

curl "http://localhost:8081/api/orders?status=IN_TRANSIT&origin=insurgentes&createdFrom=2026-08-01&page=0&size=20" \
  -H "Authorization: Bearer $TOKEN"

curl -X PATCH http://localhost:8081/api/orders/3f2a6c58-9c1f-4d3e-8b77-0f5b4a1c9d21/status \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"status":"IN_TRANSIT"}'
```

El listado admite `page`, `size` y `sort`; por omision devuelve 20 elementos ordenados por
`createdAt` descendente. La respuesta usa `PagedModel`, cuyo formato es estable entre versiones:

```json
{
  "content": [ { "id": "...", "status": "IN_TRANSIT", "origin": "...", "destination": "...", "createdAt": "...", "updatedAt": "..." } ],
  "page": { "size": 20, "number": 0, "totalElements": 1, "totalPages": 1 }
}
```
