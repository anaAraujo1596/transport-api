# transport-api

API REST para la gestion de ordenes de transporte de una empresa de movilidad.

Cubre el ciclo completo de una orden: se registra con su origen y destino, se le asigna un
conductor de la flota, se le adjuntan los documentos del viaje y se sigue su estado hasta la
entrega. Esta resuelta como cuatro microservicios independientes, cada uno con su propia base de
datos y su propio ciclo de despliegue.

---

## Indice

- [Arquitectura](#arquitectura)
- [Microservicios](#microservicios)
- [Tecnologias](#tecnologias)
- [Requisitos](#requisitos)
- [Ejecutar con Docker Compose](#ejecutar-con-docker-compose)
- [Ejecutar localmente](#ejecutar-localmente)
- [Autenticacion JWT](#autenticacion-jwt)
- [Endpoints principales](#endpoints-principales)
- [Swagger / OpenAPI](#swagger--openapi)
- [Recorrido completo](#recorrido-completo)
- [Configuracion](#configuracion)
- [Ejecutar las pruebas](#ejecutar-las-pruebas)
- [Estructura del proyecto](#estructura-del-proyecto)
- [Manejo de errores](#manejo-de-errores)
- [Observabilidad](#observabilidad)
- [Decisiones de diseno](#decisiones-de-diseno)
- [Pendiente](#pendiente)

---

## Arquitectura

```
                          ┌──────────────┐
                          │ auth-service │  emite el token
                          │    :8084     │
                          └──────┬───────┘
                                 │  mismo secreto e issuer
         ┌───────────────────────┼───────────────────────┐
         ▼                       ▼                       ▼
 ┌───────────────┐      ┌────────────────┐      ┌────────────────────┐
 │ order-service │      │ driver-service │      │ assignment-service │
 │     :8081     │      │     :8082      │      │       :8083        │
 └───────┬───────┘      └────────┬───────┘      └─────────┬──────────┘
         │                       │                        │
         │        ◀── REST ──────┼───── REST ─────────────┘
         │                       │
         ▼                       ▼                        ▼
 transport_orders        transport_drivers        transport_assignments
                                                          +
                                                   adjuntos en disco
```

Tres reglas que ordenan todo lo demas:

1. **Cada servicio es dueno de sus datos.** Tiene su propio esquema y su propio usuario de base
   de datos, con permisos unicamente sobre ese esquema. No comparten tablas ni se consultan entre
   si por base de datos.
2. **La comunicacion entre servicios es HTTP.** Cuando `assignment-service` necesita saber el
   estado de una orden, se lo pregunta a `order-service`; no lee su tabla.
3. **La identidad se emite en un solo lugar y se verifica en todos.** `auth-service` firma el
   token; los otros tres lo verifican localmente, sin llamarlo en cada peticion.

## Microservicios

| Servicio | Puerto | Responsabilidad | Base de datos |
|---|---|---|---|
| [auth-service](auth-service/) | 8084 | Emite y verifica los tokens JWT | ninguna (usuarios en memoria) |
| [order-service](order-service/) | 8081 | Ordenes: alta, consulta, filtros y flujo de estados | `transport_orders` |
| [driver-service](driver-service/) | 8082 | Conductores: alta y consulta | `transport_drivers` |
| [assignment-service](assignment-service/) | 8083 | Asigna conductor a orden y guarda los adjuntos | `transport_assignments` |

Cada uno tiene su README con el detalle de su dominio, sus reglas y sus variables de entorno.

### Flujo de estados de una orden

```
CREATED ──▶ IN_TRANSIT ──▶ DELIVERED
   │             │
   └─────────────┴────────▶ CANCELLED
```

`DELIVERED` y `CANCELLED` son finales. La regla vive en el enum `OrderStatus` y la aplica la
propia entidad: una transicion no permitida devuelve 409 y no toca la base.

### Como se valida una asignacion

```
POST /api/assignments {orderId, driverId}
  │
  ├─ 1. ¿la orden ya tiene conductor?            ── si ─▶ 409 ORDER_ALREADY_ASSIGNED
  ├─ 2. GET order-service  /api/orders/{id}      ── 404 ─▶ 404 ORDER_NOT_FOUND
  ├─ 3. GET driver-service /api/drivers/{id}     ── 404 ─▶ 404 DRIVER_NOT_FOUND
  ├─ 4. ¿el conductor esta activo?               ── no ─▶ 409 DRIVER_NOT_ACTIVE
  ├─ 5. ¿la orden esta en CREATED?               ── no ─▶ 409 ORDER_NOT_ASSIGNABLE
  └─ 6. INSERT                                          ─▶ 201 Created
```

La comprobacion local va primero porque es la mas barata y descarta el caso mas comun sin gastar
dos llamadas de red.

## Tecnologias

| Componente | Version | Uso |
|---|---|---|
| Java | 21 | Lenguaje |
| Spring Boot | 3.5.10 | Framework base |
| Spring Web | via Boot | API REST |
| Spring Data JPA + Hibernate | via Boot | Persistencia |
| Spring Security | 6.5 (via Boot) | Autenticacion y autorizacion |
| Bean Validation | via Boot | Validaciones de DTO |
| Spring Actuator | via Boot | Salud y metricas |
| MySQL | 8.0 | Base de datos |
| jjwt | 0.12.6 | Firma y verificacion de JWT |
| MapStruct | 1.6.3 | Mapeo entidad ↔ DTO |
| Lombok | via Boot | Getters de entidades |
| springdoc-openapi | 2.8.6 | Swagger / OpenAPI 3 |
| SLF4J + Logback | via Boot | Log estructurado en JSON |
| JUnit 5 + Mockito + AssertJ | via Boot | Pruebas |
| H2 | via Boot | Base en memoria para pruebas |
| Maven | 3.9+ | Construccion |
| Docker + Compose v2 | — | Ejecucion |

`auth-service` no incluye JPA ni MySQL: sus usuarios viven en memoria y no hay nada que
persistir.

## Requisitos

Para levantar todo con Docker, que es la via recomendada:

- Docker y Docker Compose v2

Para trabajar con un servicio fuera de contenedores:

- JDK 21
- Maven 3.9 o superior
- MySQL 8 accesible (o el contenedor del compose)

## Ejecutar con Docker Compose

```bash
cd transport-api
docker compose up --build
```

La primera vez tarda varios minutos: cada imagen compila su servicio con Maven dentro del
contenedor. No hace falta tener Java ni Maven instalados.

El arranque esta encadenado por chequeos de salud: primero MySQL, despues los servicios que
dependen de el, y `assignment-service` al final, cuando `order-service` y `driver-service` ya
responden sanos.

```bash
docker compose ps                          # estado y salud de cada contenedor
docker compose logs -f order-service       # seguir el log de un servicio
docker compose down                        # detener
docker compose down -v                     # detener y borrar datos y adjuntos
```

Una vez arriba:

| Servicio | URL |
|---|---|
| auth-service | http://localhost:8084 |
| order-service | http://localhost:8081 |
| driver-service | http://localhost:8082 |
| assignment-service | http://localhost:8083 |
| MySQL | `localhost:3307` (usuario `root`, contrasena `root`) |

MySQL se publica en 3307 para no chocar con una instalacion local en el puerto estandar.

## Ejecutar localmente

Util para depurar un servicio mientras el resto sigue en contenedores. Cada modulo se arranca por
su cuenta desde su propia carpeta:

```bash
cd order-service
mvn clean spring-boot:run
```

Cada modulo trae ademas su propio `docker-compose.yml`, que levanta solo ese servicio: los tres
que persisten lo hacen junto a su MySQL, publicado en un puerto distinto en cada caso (3307, 3308
y 3309) para poder convivir; el de `auth-service` levanta unicamente el servicio, porque no tiene
base de datos.

> No levantes el compose raiz y los de los modulos a la vez: comparten nombres de contenedor y
> chocan.

El detalle de variables y puertos de cada servicio esta en su README:
[auth](auth-service/README.md), [order](order-service/README.md),
[driver](driver-service/README.md), [assignment](assignment-service/README.md).

Para generar los jar sin ejecutar:

```bash
cd order-service
mvn clean package
```

## Autenticacion JWT

Todos los endpoints bajo `/api/**` exigen un token. Se obtiene en `auth-service` y sirve en los
cuatro servicios, porque comparten la clave de firma y el emisor.

**Usuarios de la prueba**

| Usuario | Contrasena | Roles |
|---|---|---|
| `admin` | `admin123` | `ADMIN`, `OPERADOR` |
| `operador` | `operador123` | `OPERADOR` |

Se definen en el `application.yml` de `auth-service` y se cargan en un
`InMemoryUserDetailsManager` al arrancar; las contrasenas se cifran con BCrypt en ese momento.

**Obtener un token**

```bash
curl -X POST http://localhost:8084/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"operador","password":"operador123"}'
```

```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
  "tokenType": "Bearer",
  "expiresIn": 3600,
  "expiresAt": "2026-08-27T16:32:10Z",
  "username": "operador",
  "roles": ["OPERADOR"]
}
```

**Usarlo**

```bash
curl http://localhost:8081/api/orders -H "Authorization: Bearer <token>"
```

**Como funciona.** El token es un JWT firmado con HS256: lleva el usuario en el `subject`, los
roles en el claim `roles` y el emisor configurado. Cada servicio tiene un `OncePerRequestFilter`
que lee la cabecera `Authorization`, verifica firma, emisor y vigencia, y publica la
autenticacion en el contexto. Si el token falta o no es valido, el filtro no rechaza la peticion:
deja el contexto vacio y es la configuracion de autorizacion la que responde 401. La API es sin
estado: no hay sesion ni cookie.

Rutas publicas en todos los servicios: `/auth/login` (solo en auth-service),
`/actuator/health`, `/actuator/info`, `/swagger-ui/**` y `/v3/api-docs/**`. Cualquier otra ruta
exige token, no solo `/api/**`: un endpoint nuevo nace cerrado y hay que abrirlo a proposito.

## Endpoints principales

Todos exigen `Authorization: Bearer <token>` salvo `/auth/login`.

### auth-service · `:8084`

| Metodo | Ruta | Descripcion |
|---|---|---|
| `POST` | `/auth/login` | **Publico.** Credenciales → token |
| `GET` | `/api/auth/me` | Usuario y roles del token recibido |

### order-service · `:8081`

| Metodo | Ruta | Descripcion |
|---|---|---|
| `POST` | `/api/orders` | Crea una orden en estado `CREATED`. Devuelve 201 y `Location` |
| `GET` | `/api/orders/{id}` | Consulta por UUID |
| `GET` | `/api/orders` | Listado paginado con filtros |
| `PATCH` | `/api/orders/{id}/status` | Cambia el estado validando el flujo |

Filtros del listado, todos opcionales y combinables: `status`, `createdFrom`, `createdTo`,
`origin`, `destination`, mas `page`, `size` y `sort`. El rango de fechas aplica sobre la fecha de
creacion en UTC e incluye ambos extremos; origen y destino buscan por coincidencia parcial sin
distinguir mayusculas.

### driver-service · `:8082`

| Metodo | Ruta | Descripcion |
|---|---|---|
| `POST` | `/api/drivers` | Registra un conductor activo. Devuelve 201 y `Location` |
| `GET` | `/api/drivers/active` | Conductores activos, ordenados por nombre |
| `GET` | `/api/drivers/{id}` | Consulta por UUID |

### assignment-service · `:8083`

| Metodo | Ruta | Descripcion |
|---|---|---|
| `POST` | `/api/assignments` | Asigna un conductor a una orden. Devuelve 201 y `Location` |
| `GET` | `/api/assignments/{id}` | Consulta por UUID |
| `POST` | `/api/assignments/{id}/attachments` | Adjunta un PDF o una imagen (multipart, parte `file`) |
| `GET` | `/api/assignments/{id}/attachments` | Lista los adjuntos de la asignacion |

Adjuntos aceptados: PDF (`application/pdf`), PNG (`image/png`) y JPG (`image/jpeg`), hasta 5 MB.
Se valida la extension, el Content-Type, que ambos coincidan y que los primeros bytes del archivo
correspondan al formato. El binario se guarda en disco; en la base solo quedan sus metadatos.

## Swagger / OpenAPI

Cada servicio publica su propia documentacion interactiva:

| Servicio | Swagger UI | OpenAPI JSON |
|---|---|---|
| auth-service | http://localhost:8084/swagger-ui.html | http://localhost:8084/v3/api-docs |
| order-service | http://localhost:8081/swagger-ui.html | http://localhost:8081/v3/api-docs |
| driver-service | http://localhost:8082/swagger-ui.html | http://localhost:8082/v3/api-docs |
| assignment-service | http://localhost:8083/swagger-ui.html | http://localhost:8083/v3/api-docs |

Para probar los endpoints protegidos desde Swagger: obtener el token en `/auth/login`, pulsar
**Authorize** y pegarlo. Cada operacion documenta sus codigos de respuesta y el esquema del error.

## Recorrido completo

Los cuatro servicios trabajando juntos, de principio a fin:

```bash
# 1. Obtener un token
TOKEN=$(curl -s -X POST http://localhost:8084/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"operador","password":"operador123"}' | jq -r .accessToken)

# 2. Crear una orden
ORDER=$(curl -s -X POST http://localhost:8081/api/orders \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"origin":"Av. Insurgentes Sur 1602, CDMX","destination":"Naucalpan, Edo. Mex."}' | jq -r .id)

# 3. Registrar un conductor
DRIVER=$(curl -s -X POST http://localhost:8082/api/drivers \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"name":"Maria Fernanda Lopez Rios","licenseNumber":"CDMX-A1234567"}' | jq -r .id)

# 4. Asignar el conductor a la orden
ASSIGNMENT=$(curl -s -X POST http://localhost:8083/api/assignments \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d "{\"orderId\":\"$ORDER\",\"driverId\":\"$DRIVER\"}" | jq -r .id)

# 5. Adjuntar la carta porte
curl -X POST http://localhost:8083/api/assignments/$ASSIGNMENT/attachments \
  -H "Authorization: Bearer $TOKEN" \
  -F "file=@carta-porte.pdf;type=application/pdf"

# 6. Poner la orden en ruta y consultarla
curl -X PATCH http://localhost:8081/api/orders/$ORDER/status \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"status":"IN_TRANSIT"}'

curl "http://localhost:8081/api/orders?status=IN_TRANSIT&origin=insurgentes" \
  -H "Authorization: Bearer $TOKEN"
```

En PowerShell, el primer paso sin `jq`:

```powershell
$token = (Invoke-RestMethod -Method Post -Uri http://localhost:8084/auth/login `
  -ContentType "application/json" `
  -Body '{"username":"operador","password":"operador123"}').accessToken
```

## Configuracion

Los valores por defecto sirven para levantar todo sin tocar nada. Para cambiarlos, copiar
[.env.example](.env.example) como `.env`: Docker Compose lo lee solo y el archivo esta excluido
del repositorio.

```bash
cp .env.example .env          # Linux / macOS
Copy-Item .env.example .env   # Windows PowerShell
```

| Variable | Por defecto | Para que sirve |
|---|---|---|
| `JWT_SECRET` | clave de desarrollo | Clave HMAC de firma, minimo 32 caracteres |
| `JWT_ISSUER` | `transport-api` | Emisor que los servicios exigen |
| `JWT_EXPIRATION` | `1h` | Vigencia del token |
| `ADMIN_USERNAME` / `ADMIN_PASSWORD` | `admin` / `admin123` | Usuario administrador |
| `OPERADOR_USERNAME` / `OPERADOR_PASSWORD` | `operador` / `operador123` | Usuario operador |
| `MYSQL_ROOT_PASSWORD` | `root` | Contrasena de root de MySQL |
| `MYSQL_PORT` | `3307` | Puerto publicado de MySQL |
| `ORDER_PORT` / `DRIVER_PORT` / `ASSIGNMENT_PORT` / `AUTH_PORT` | 8081-8084 | Puertos publicados |

**`JWT_SECRET` es el punto que mas importa.** La usa `auth-service` para firmar y los otros tres
para verificar, asi que tiene que ser identica en los cuatro; si difiere, todo responde 401 sin
mas pista que el log. En cualquier despliegue real se inyecta desde un gestor de secretos y nunca
viaja en el repositorio.

Cada servicio admite ademas sus propias variables (base de datos, niveles de log, directorio de
adjuntos, tiempos de espera). Estan documentadas en su README.

### Base de datos

Una sola instancia de MySQL 8 con un esquema y un usuario por servicio. La separacion no depende
de la disciplina del codigo: cada usuario tiene permisos unicamente sobre su esquema, asi que
aunque un servicio intentara leer las tablas de otro, el motor se lo impediria.

Los esquemas y usuarios se crean con
[docker/mysql/init/01-esquemas.sql](docker/mysql/init/01-esquemas.sql), que MySQL ejecuta una sola
vez, cuando su volumen esta vacio. Si se modifica ese script hay que rehacer el volumen:

```bash
docker compose down -v && docker compose up --build
```

Las tablas las genera Hibernate con `ddl-auto: update` mientras el modelo esta en construccion.

## Ejecutar las pruebas

Cada modulo corre sus pruebas de forma independiente. **No necesitan MySQL, ni Docker, ni que los
otros servicios esten levantados**: usan H2 en memoria y un servidor HTTP simulado.

```bash
cd order-service      && mvn test
cd ../driver-service  && mvn test
cd ../assignment-service && mvn test
cd ../auth-service    && mvn test
```

Que cubren:

| Servicio | Pruebas |
|---|---|
| order-service | Entidad y flujo de estados, validaciones de DTO, mapper, Specifications de los filtros sobre H2, servicio con Mockito, controlador con `@WebMvcTest`, manejador de errores con MockMvc y el filtro de log |
| driver-service | Servicio con Mockito, controlador, repositorio sobre H2 (consulta derivada y restriccion unica), JWT y filtro de log |
| assignment-service | Servicio con Mockito, clientes HTTP contra `MockRestServiceServer` (200, 404, 500, 401, conexion rechazada, timeout), validador y almacenamiento de adjuntos, controladores y filtro de log |
| auth-service | Servicio de login con Mockito, `SecurityFilterChainTest` que recorre la cadena de seguridad completa con los filtros activos, JWT y filtro de log |

Cada servicio incluye ademas una prueba de arranque de contexto contra H2, que detecta errores de
configuracion sin depender de MySQL.

## Estructura del proyecto

```
transport-api/
├── docker-compose.yml          # levanta los cuatro servicios y MySQL
├── .env.example                # variables sobrescribibles
├── docker/
│   └── mysql/init/             # esquemas y usuarios, se ejecuta al crear el volumen
├── auth-service/
├── order-service/
├── driver-service/
└── assignment-service/
```

Los cuatro modulos comparten la misma organizacion interna:

```
<servicio>/
├── Dockerfile                  # build multietapa, usuario no root, healthcheck
├── docker-compose.yml          # levanta solo este servicio y su base
├── pom.xml
├── README.md
└── src/
    ├── main/java/com/movilidad/transport/<dominio>/
    │   ├── config/             # SecurityConfig, OpenApiConfig, filtros de correlacion y log
    │   ├── controller/         # endpoints REST, validan y delegan
    │   ├── dto/                # contratos de entrada y salida, records con validaciones
    │   ├── entity/             # entidades JPA
    │   ├── exception/          # ApiError, excepciones de negocio, @RestControllerAdvice
    │   ├── mapper/             # MapStruct
    │   ├── repository/         # Spring Data JPA
    │   ├── security/           # JwtService, filtro JWT, handlers 401/403
    │   └── service/            # logica de negocio, unica capa que abre transacciones
    ├── main/resources/
    │   ├── application.yml
    │   └── application-docker.yml
    └── test/
```

Dos modulos agregan paquetes propios:

- `assignment-service`: `client/` (los clientes HTTP a order y driver) y `storage/` (escritura de
  los adjuntos en disco).
- `auth-service`: no tiene `entity/`, `repository/` ni `mapper/`, porque no persiste nada.

## Manejo de errores

Los cuatro servicios devuelven el mismo cuerpo de error, en cualquier situacion:

```json
{
  "timestamp": "2026-08-27T15:32:10.114Z",
  "status": 409,
  "error": "Conflict",
  "code": "INVALID_STATUS_TRANSITION",
  "message": "No se puede pasar de DELIVERED a IN_TRANSIT",
  "path": "/api/orders/3f2a6c58-9c1f-4d3e-8b77-0f5b4a1c9d21/status",
  "correlationId": "6f1c9a12-5d0e-4e7a-9a02-2d3f0f6a11bc",
  "violations": []
}
```

`code` es un codigo interno estable, pensado para que el cliente decida sin analizar mensajes.
`violations` solo aparece en errores de validacion, con el campo, el motivo y el valor rechazado.
El `correlationId` es el mismo que viaja en la cabecera `X-Correlation-Id` y en los logs.

Lo produce un `@RestControllerAdvice` por servicio, que cubre reglas de negocio, validaciones de
cuerpo y de parametros, UUID mal formados, enums inexistentes, JSON ilegible, metodos y tipos de
contenido no soportados, violaciones de integridad y el caso no previsto. Los 401 y 403 los
emiten los handlers de Spring Security con el mismo formato, porque esas excepciones se lanzan en
la cadena de filtros y nunca llegan al `DispatcherServlet`.

El catalogo completo de codigos esta en el README de cada servicio.

## Observabilidad

**Log estructurado.** Los cuatro servicios escriben en JSON por la salida estandar, en formato
ECS, con SLF4J sobre Logback. Cada peticion atendida deja una linea al terminar:

```json
{
  "@timestamp": "2026-08-27T15:32:10.114Z",
  "log.level": "INFO",
  "service.name": "order-service",
  "correlationId": "6f1c9a12-5d0e-4e7a-9a02-2d3f0f6a11bc",
  "http.method": "PATCH",
  "http.path": "/api/orders/3f2a6c58-9c1f-4d3e-8b77-0f5b4a1c9d21/status",
  "http.route": "/api/orders/{id}/status",
  "http.status": "409",
  "http.duration_ms": "37",
  "user.name": "operador",
  "message": "PATCH /api/orders/3f2a6c58-.../status -> 409 en 37 ms"
}
```

Los campos van en el MDC, no incrustados en el mensaje, para poder filtrar por estado o agregar
por duracion sin analizar cadenas. El nivel depende del resultado: `INFO` en el camino normal,
`WARN` en 4xx o si la peticion supera dos segundos, `ERROR` en 5xx.

**Datos sensibles.** La cabecera `Authorization` nunca se registra; los cuerpos de las peticiones
tampoco, que es donde viajan las contrasenas; los parametros de consulta que puedan llevar una
credencial se enmascaran. Un intento de login fallido no registra el usuario tecleado.

**Rastreo entre servicios.** El `X-Correlation-Id` se genera en el borde si no viene, viaja en el
MDC y se devuelve en la respuesta. `assignment-service` lo reenvia a los servicios que consulta,
asi que una asignacion fallida se reconstruye completa:

```bash
docker compose logs --no-log-prefix | grep 6f1c9a12-5d0e-4e7a-9a02-2d3f0f6a11bc
```

**Metricas.** Cada servicio expone `/actuator/health`, `/actuator/info`, `/actuator/metrics` y
`/actuator/prometheus`. Solo los dos primeros son publicos; el resto exige rol `ADMIN`.

Para depurar con una consola legible en vez de JSON, comentar el bloque `logging.structured` del
`application.yml` del servicio: debajo queda el patron de texto con el `correlationId` incluido.

## Decisiones de diseno

- **Las reglas de negocio viven en el dominio.** El flujo de estados lo aplica la entidad `Order`,
  no la capa de servicio. Asi no hay dos sitios donde la misma regla pueda divergir.
- **Una sola instancia de MySQL en el compose**, con un esquema y un usuario por servicio, en vez
  de tres instancias. La separacion se mantiene y el stack cabe en una laptop; en produccion cada
  esquema iria a su propia instancia.
- **Los enums se duplican entre servicios en vez de compartirse en una libreria comun.** Un
  artefacto de dominio compartido acopla los despliegues y le quita a los microservicios buena
  parte de su razon de ser.
- **`assignment-service` propaga el token del usuario** a los servicios que consulta, en lugar de
  usar credenciales propias, para que apliquen los permisos de quien realmente pide la asignacion.
- **Un 404 remoto es informacion de negocio; cualquier otro fallo remoto es un problema de
  integracion.** Por eso se traducen a 404 y a 502/503 respectivamente, nunca a un 4xx propio: el
  cliente no se equivoco al pedir.
- **Los binarios no entran a la base de datos.** Una tabla con blobs crece sin control, encarece
  los respaldos y obliga a leer el archivo entero para cualquier consulta.
- **Los adjuntos se validan por su contenido, no solo por lo que declaran.** El nombre y el
  Content-Type los escribe quien sube el archivo; los primeros bytes los pone el formato.

## Pendiente

- Un API gateway al frente, para no exponer cuatro puertos.
- Reintentos y cortacircuitos en las llamadas entre servicios.
- Esquema versionado con migraciones en lugar de `ddl-auto: update`.
- Descarga de los adjuntos y traslado a un almacenamiento de objetos.
- Baja y reactivacion de conductores.
- Refresh tokens y revocacion.
