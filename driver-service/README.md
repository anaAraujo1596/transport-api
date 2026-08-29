# driver-service

Microservicio de gestion de conductores de la flota. Mantiene la misma arquitectura, versiones
y convenciones que el `order-service`: cambia el dominio, no la forma de trabajar.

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
src/main/java/com/movilidad/transport/driver
├── DriverServiceApplication.java
├── config          # SecurityConfig, OpenApiConfig, filtro de correlacion
├── controller      # endpoints REST
├── dto             # contratos de entrada/salida con validaciones
├── entity          # Driver y la base auditada (createdAt/updatedAt)
├── exception       # ApiError, excepciones de negocio y @RestControllerAdvice
├── mapper          # DriverMapper (MapStruct) y su configuracion comun
├── repository      # repositorio Spring Data JPA
├── security        # JwtService, filtro de autenticacion y handlers 401/403
└── service         # logica de negocio
```

## Requisitos previos

- JDK 21
- Maven 3.9 o superior
- MySQL 8 en ejecucion, o Docker para levantarlo con el compose incluido

## Base de datos

```sql
CREATE DATABASE transport_drivers CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'transport'@'%' IDENTIFIED BY 'transport';
GRANT ALL PRIVILEGES ON transport_drivers.* TO 'transport'@'%';
FLUSH PRIVILEGES;
```

Cada microservicio tiene su propio esquema: no comparten tablas ni se consultan entre si por
base de datos.

## Ejecutar en local

```bash
mvn clean spring-boot:run
```

El servicio queda en `http://localhost:8082`.

Si MySQL se levanto con el `docker-compose.yml` de este modulo, el puerto publicado es el 3308:

```bash
# Windows PowerShell
$env:DB_PORT="3308"; mvn spring-boot:run

# Linux / macOS
DB_PORT=3308 mvn spring-boot:run
```

## Ejecutar con Docker

```bash
docker compose up --build
docker compose down -v   # detener y borrar el volumen de datos
```

## Pruebas

```bash
mvn test
```

Usan H2 en memoria mediante el perfil `test`, no requieren MySQL.

## Documentacion de la API

- Swagger UI: http://localhost:8082/swagger-ui.html
- OpenAPI JSON: http://localhost:8082/v3/api-docs

## Modelo

| Columna | Tipo | Notas |
|---|---|---|
| `id` | `char(36)` | UUID, clave primaria |
| `name` | `varchar(120)` | |
| `license_number` | `varchar(30)` | unico, normalizado en mayusculas |
| `active` | `boolean` | indexado; todo conductor se da de alta activo |
| `created_at` | `datetime(6)` | auditoria de Spring Data |
| `updated_at` | `datetime(6)` | auditoria de Spring Data |

El numero de licencia es la clave natural del conductor. Se guarda en mayusculas y sin espacios
para que la comparacion no dependa de como lo teclee el usuario, y la tabla lo respalda con una
restriccion unica: el servicio verifica antes para dar un mensaje util, pero la garantia real
frente a dos altas simultaneas la da la base.

## Endpoints

Todos requieren el bearer token.

| Metodo | Ruta | Respuesta | Descripcion |
|---|---|---|---|
| `POST` | `/api/drivers` | 201 + `Location` | Registra un conductor activo |
| `GET` | `/api/drivers/active` | 200 | Conductores activos, ordenados por nombre |
| `GET` | `/api/drivers/{id}` | 200 | Consulta por UUID |

```bash
TOKEN=...

curl -X POST http://localhost:8082/api/drivers \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"name":"Maria Fernanda Lopez Rios","licenseNumber":"CDMX-A1234567"}'

curl http://localhost:8082/api/drivers/active -H "Authorization: Bearer $TOKEN"
```

El listado de activos no se pagina: es una lista acotada por naturaleza y se consume completa
al momento de asignar una orden.

## Seguridad

La API es stateless y espera un bearer token JWT (HS256) emitido por el `auth-service`, con el
claim `roles` y el issuer configurado en `security.jwt.issuer`. El secreto y el emisor deben
coincidir con los del resto de servicios.

Rutas publicas: `/actuator/health`, `/actuator/info`, `/swagger-ui/**` y `/v3/api-docs/**`.

## Errores

Mismo contrato que el `order-service`:

```json
{
  "timestamp": "2026-08-27T15:32:10.114Z",
  "status": 409,
  "error": "Conflict",
  "code": "DUPLICATE_LICENSE_NUMBER",
  "message": "Ya existe un conductor registrado con la licencia CDMX-A1234567",
  "path": "/api/drivers",
  "correlationId": "6f1c9a12-5d0e-4e7a-9a02-2d3f0f6a11bc"
}
```

| `code` | HTTP | Cuando ocurre |
|---|---|---|
| `DUPLICATE_LICENSE_NUMBER` | 409 | La licencia ya esta registrada |
| `DRIVER_NOT_FOUND` | 404 | El UUID no corresponde a ningun conductor |
| `VALIDATION_ERROR` | 400 | Nombre o licencia que incumplen las restricciones |
| `INVALID_UUID` | 400 | Identificador mal formado |
| `MALFORMED_REQUEST` | 400 | JSON que no se puede interpretar |
| `UNAUTHORIZED` | 401 | Falta el token o no es valido |
| `FORBIDDEN` | 403 | El token no tiene los permisos requeridos |
| `DATA_INTEGRITY_VIOLATION` | 409 | Restriccion de base violada, por ejemplo dos altas simultaneas |
| `INTERNAL_ERROR` | 500 | Error no controlado; el detalle queda en el log |

## Variables de entorno

| Variable | Valor por defecto | Descripcion |
|---|---|---|
| `SERVER_PORT` | `8082` | Puerto HTTP |
| `SPRING_PROFILES_ACTIVE` | (ninguno) | `docker` baja el detalle del log y marca el entorno |
| `LOG_STRUCTURED_FORMAT` | `ecs` | Formato del log JSON: `ecs`, `logstash` o `gelf` |
| `ENVIRONMENT` | `local` | Valor del campo `service.environment` del log |
| `DB_HOST` / `DB_PORT` | `localhost` / `3306` | Servidor MySQL |
| `DB_NAME` | `transport_drivers` | Esquema |
| `DB_USER` / `DB_PASSWORD` | `transport` / `transport` | Credenciales |
| `JPA_DDL_AUTO` | `update` | Estrategia de esquema de Hibernate |
| `JWT_SECRET` | clave de desarrollo | Clave HMAC, minimo 32 caracteres |
| `JWT_ISSUER` | `transport-api` | Emisor esperado del token |
| `LOG_LEVEL_APP` | `DEBUG` (`INFO` en docker) | Nivel de log del paquete de la aplicacion |

## Pendiente

Baja y reactivacion de conductores. La entidad ya distingue activos de inactivos, pero todavia
no hay endpoint que cambie ese estado.
