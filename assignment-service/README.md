# assignment-service

Microservicio que asigna un conductor a una orden de transporte. Es el unico de los tres que
depende de los otros: antes de registrar nada consulta a `order-service` y a `driver-service`.

Mantiene la misma arquitectura, versiones y convenciones que el resto.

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
src/main/java/com/movilidad/transport/assignment
├── AssignmentServiceApplication.java
├── client          # OrderClient, DriverClient y la traduccion de fallos remotos
│   └── dto         # vistas minimas de Order y Driver
├── config          # SecurityConfig, RestClientConfig, OpenApiConfig, filtro de correlacion
├── controller      # endpoints REST
├── dto             # contratos de entrada/salida con validaciones
├── entity          # Assignment y la base auditada
├── exception       # ApiError, excepciones de negocio e integracion, @RestControllerAdvice
├── mapper          # AssignmentMapper (MapStruct)
├── repository      # repositorios Spring Data JPA
├── security        # JwtService, filtro de autenticacion y handlers 401/403
├── service         # logica de negocio y validacion de adjuntos
└── storage         # escritura de los adjuntos en disco
```

## Como valida una asignacion

```
POST /api/assignments {orderId, driverId}
  │
  ├─ 1. ¿la orden ya tiene conductor?  ── si ─▶ 409 ORDER_ALREADY_ASSIGNED
  │      (consulta local, no gasta red)
  ├─ 2. GET order-service /api/orders/{orderId}   ── 404 ─▶ 404 ORDER_NOT_FOUND
  ├─ 3. GET driver-service /api/drivers/{driverId} ── 404 ─▶ 404 DRIVER_NOT_FOUND
  ├─ 4. ¿conductor activo?  ── no ─▶ 409 DRIVER_NOT_ACTIVE
  ├─ 5. ¿orden en CREATED?  ── no ─▶ 409 ORDER_NOT_ASSIGNABLE
  └─ 6. INSERT ─▶ 201 Created
```

La verificacion local va primero porque es la mas barata y descarta el caso mas comun sin gastar
dos llamadas de red. La escritura no envuelve a las llamadas remotas en una transaccion: sostener
una conexion de base mientras se espera a otro servicio es la forma habitual de agotar el pool.
Frente a dos peticiones simultaneas para la misma orden, quien decide es la restriccion unica
sobre `order_id`.

## Clientes HTTP

Se usa `RestClient` (el cliente sincrono de Spring 6.1, sucesor de `RestTemplate`) con un bean
por servicio remoto, cada uno con su URL base y tiempos de espera propios.

**Que se propaga.** Un interceptor reenvia a los servicios remotos el bearer token de quien
llama y el `X-Correlation-Id` de la peticion. Se propaga el token del usuario en lugar de usar
credenciales de servicio para que `order-service` y `driver-service` apliquen los permisos de
quien realmente pide la asignacion; y el mismo identificador de correlacion permite reconstruir
una asignacion fallida leyendo los logs de los tres servicios.

**Como se traducen los fallos.** La distincion que importa es entre un 404 y todo lo demas:

| Respuesta remota | Resultado |
|---|---|
| 200 | El dato |
| 404 | `Optional.empty()`, que el servicio convierte en `ORDER_NOT_FOUND` o `DRIVER_NOT_FOUND` (404) |
| Otro 4xx o 5xx | `EXTERNAL_SERVICE_ERROR` → **502** |
| Sin respuesta: conexion rechazada, host desconocido, timeout | `EXTERNAL_SERVICE_UNAVAILABLE` → **503** |
| Cuerpo ilegible | `EXTERNAL_SERVICE_ERROR` → **502** |

Un 404 remoto es informacion de negocio; cualquier otro fallo es un problema de la integracion y
no debe confundirse con un dato. Por eso nunca se traduce a un 4xx propio: el cliente no se
equivoco al pedir. La diferencia entre 502 y 503 tambien es deliberada: solo el 503 invita a
reintentar.

## Requisitos previos

- JDK 21
- Maven 3.9 o superior
- MySQL 8, o Docker
- `order-service` y `driver-service` en ejecucion

## Base de datos

```sql
CREATE DATABASE transport_assignments CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'transport'@'%' IDENTIFIED BY 'transport';
GRANT ALL PRIVILEGES ON transport_assignments.* TO 'transport'@'%';
FLUSH PRIVILEGES;
```

La tabla guarda `order_id` y `driver_id` como UUID sueltos: viven en otras bases, asi que no hay
claves foraneas entre servicios.

## Ejecutar en local

```bash
mvn clean spring-boot:run
```

Queda en `http://localhost:8083` y espera a los otros servicios en 8081 y 8082. Para apuntarlos
a otro lado:

```bash
# Windows PowerShell
$env:ORDER_SERVICE_URL="http://localhost:9081"; mvn spring-boot:run

# Linux / macOS
ORDER_SERVICE_URL=http://localhost:9081 mvn spring-boot:run
```

## Ejecutar con Docker

```bash
docker compose up --build
docker compose down -v
```

El compose levanta el servicio y su base; los otros dos se esperan corriendo aparte y se
alcanzan por `host.docker.internal`.

## Pruebas

```bash
mvn test
```

Usan H2 en memoria y un servidor HTTP simulado (`MockRestServiceServer`): no requieren MySQL ni
que los otros servicios esten levantados.

## Documentacion de la API

- Swagger UI: http://localhost:8083/swagger-ui.html
- OpenAPI JSON: http://localhost:8083/v3/api-docs

## Endpoints

| Metodo | Ruta | Respuesta | Descripcion |
|---|---|---|---|
| `POST` | `/api/assignments` | 201 + `Location` | Asigna un conductor a una orden |
| `GET` | `/api/assignments/{id}` | 200 | Consulta por UUID |
| `POST` | `/api/assignments/{id}/attachments` | 201 | Adjunta un PDF o una imagen |
| `GET` | `/api/assignments/{id}/attachments` | 200 | Lista los adjuntos de la asignacion |

```bash
TOKEN=...

curl -X POST http://localhost:8083/api/assignments \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"orderId":"3f2a6c58-9c1f-4d3e-8b77-0f5b4a1c9d21","driverId":"9b7c1e44-2f30-4a86-9c0d-5b2e8f7a3d10"}'

curl -X POST http://localhost:8083/api/assignments/c41d8a90-6b2e-4f15-8a77-1d0e9c4b7f32/attachments \
  -H "Authorization: Bearer $TOKEN" \
  -F "file=@carta-porte.pdf;type=application/pdf"

curl -X POST http://localhost:8083/api/assignments/c41d8a90-6b2e-4f15-8a77-1d0e9c4b7f32/attachments \
  -H "Authorization: Bearer $TOKEN" \
  -F "file=@evidencia.jpg;type=image/jpeg"
```

## Adjuntos

Cada asignacion admite documentos e imagenes. El binario se guarda en el directorio configurado
y en la base solo quedan sus metadatos: una tabla con blobs crece sin control, encarece los
respaldos y obliga a leer el archivo entero para cualquier consulta.

**Formatos aceptados**

| Tipo | Content-Type | Extensiones | Firma binaria |
|---|---|---|---|
| PDF | `application/pdf` | `.pdf` | `%PDF` |
| Imagen | `image/png` | `.png` | `\x89PNG` |
| Imagen | `image/jpeg` | `.jpg`, `.jpeg` | `\xFF\xD8\xFF` |

El tipo de adjunto (`PDF` o `IMAGE`) se deduce del archivo; no lo elige el cliente.

**Que se valida, en este orden**

1. Que el archivo no venga vacio.
2. Que no exceda `attachments.max-file-size`.
3. Que el nombre sea utilizable: se descarta la ruta y se rechazan los nombres vacios o con `..`.
4. Que el Content-Type declarado este en la lista de aceptados.
5. Que la extension corresponda a ese Content-Type (un `.png` declarado `application/pdf` se rechaza).
6. Que **los primeros bytes del archivo correspondan al formato**.

La ultima comprobacion es la que de verdad protege: el nombre y el Content-Type los escribe quien
sube el archivo, asi que renombrar un ejecutable a `.pdf` y declararlo `application/pdf` es
trivial. Los primeros bytes, en cambio, los pone el formato.

**Almacenamiento.** El archivo se escribe con un nombre generado (`<uuid>.<ext>`), nunca con el
del cliente: dos usuarios pueden subir `evidencia.jpg` el mismo dia, y un nombre controlado por
quien sube el archivo es la puerta de entrada clasica para escribir donde no se debe. El nombre
original se conserva en la base solo para mostrarlo. Si el registro de los metadatos falla
despues de haber escrito el archivo, este se borra: es preferible perderlo a acumular archivos
huerfanos que nadie sabe a que asignacion pertenecian.

El directorio es un area de paso. En un despliegue real los archivos irian a un almacenamiento
de objetos y la base guardaria la referencia externa; el punto de extension es
`AttachmentStorage`. En Docker el directorio se monta como volumen para que los archivos
sobrevivan al contenedor.

**Errores de adjuntos**

| Situacion | `code` | HTTP |
|---|---|---|
| Vacio, extension, Content-Type o contenido invalidos | `INVALID_ATTACHMENT` | 400 |
| Falta la parte `file` o el multipart es invalido | `INVALID_MULTIPART_REQUEST` | 400 |
| Excede el tamano permitido | `ATTACHMENT_TOO_LARGE` | 413 |
| No se pudo escribir en disco | `ATTACHMENT_STORAGE_ERROR` | 500 |

Hay dos limites de tamano y son distintos a proposito: `attachments.max-file-size` (5 MB) es el
del negocio y produce un mensaje util; `spring.servlet.multipart.max-file-size` (10 MB) es el
tope duro del contenedor y actua solo como red de seguridad cuando el archivo es tan grande que
ni siquiera termina de leerse.

## Errores

| `code` | HTTP | Cuando ocurre |
|---|---|---|
| `ORDER_NOT_FOUND` | 404 | order-service no conoce la orden |
| `DRIVER_NOT_FOUND` | 404 | driver-service no conoce al conductor |
| `ASSIGNMENT_NOT_FOUND` | 404 | El UUID no corresponde a ninguna asignacion |
| `DRIVER_NOT_ACTIVE` | 409 | El conductor esta dado de baja |
| `ORDER_NOT_ASSIGNABLE` | 409 | La orden no esta en estado CREATED |
| `ORDER_ALREADY_ASSIGNED` | 409 | La orden ya tiene conductor |
| `VALIDATION_ERROR` | 400 | Falta `orderId` o `driverId` |
| `INVALID_UUID` | 400 | Identificador mal formado |
| `INVALID_ATTACHMENT` | 400 | El archivo adjunto no cumple las reglas de aceptacion |
| `INVALID_MULTIPART_REQUEST` | 400 | Falta la parte `file` o el multipart es invalido |
| `ATTACHMENT_TOO_LARGE` | 413 | El adjunto excede el tamano permitido |
| `ATTACHMENT_STORAGE_ERROR` | 500 | No se pudo escribir el adjunto en disco |
| `EXTERNAL_SERVICE_ERROR` | 502 | Un servicio remoto respondio con error |
| `EXTERNAL_SERVICE_UNAVAILABLE` | 503 | Un servicio remoto no respondio |
| `UNAUTHORIZED` | 401 | Falta el token o no es valido |
| `INTERNAL_ERROR` | 500 | Error no controlado; el detalle queda en el log |

## Variables de entorno

| Variable | Valor por defecto | Descripcion |
|---|---|---|
| `SERVER_PORT` | `8083` | Puerto HTTP |
| `ORDER_SERVICE_URL` | `http://localhost:8081` | URL base de order-service |
| `DRIVER_SERVICE_URL` | `http://localhost:8082` | URL base de driver-service |
| `CLIENTS_CONNECT_TIMEOUT` | `2s` | Espera maxima para establecer conexion |
| `CLIENTS_READ_TIMEOUT` | `5s` | Espera maxima por la respuesta |
| `ATTACHMENTS_DIR` | `./data/attachments` | Directorio donde se guardan los adjuntos |
| `ATTACHMENTS_MAX_FILE_SIZE` | `5MB` | Tamano maximo por adjunto |
| `MULTIPART_MAX_FILE_SIZE` | `10MB` | Tope duro del contenedor |
| `DB_HOST` / `DB_PORT` | `localhost` / `3306` | Servidor MySQL |
| `DB_NAME` | `transport_assignments` | Esquema |
| `DB_USER` / `DB_PASSWORD` | `transport` / `transport` | Credenciales |
| `JWT_SECRET` | clave de desarrollo | Clave HMAC, identica en todos los servicios |
| `JWT_ISSUER` | `transport-api` | Emisor esperado del token |
| `SPRING_PROFILES_ACTIVE` | (ninguno) | `docker` baja el detalle del log y marca el entorno |
| `LOG_STRUCTURED_FORMAT` | `ecs` | Formato del log JSON: `ecs`, `logstash` o `gelf` |
| `ENVIRONMENT` | `local` | Valor del campo `service.environment` del log |

## Pendiente

- Descarga de los adjuntos: hoy se pueden subir y listar, pero no recuperar por la API.
- Traslado de los archivos a un almacenamiento de objetos; el directorio local es un area de paso.
- Reintentos y cortacircuitos sobre las llamadas remotas: hoy un fallo se reporta de inmediato
  al cliente.
