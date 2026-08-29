# auth-service

Emite los tokens JWT que aceptan `order-service`, `driver-service` y `assignment-service`.

Es el unico servicio sin base de datos: los usuarios de la prueba viven en memoria.

## Stack

| Componente | Version |
|---|---|
| Java | 21 |
| Spring Boot | 3.5.10 |
| Spring Security | 6.5 (via Boot) |
| Maven | 3.9+ |
| springdoc-openapi | 2.8.6 |
| jjwt | 0.12.6 |

## Estructura

```
src/main/java/com/movilidad/transport/auth
├── AuthServiceApplication.java
├── config          # SecurityConfig, OpenApiConfig, usuarios en memoria, filtro de correlacion
├── controller      # /auth/login y /api/auth/me
├── dto             # LoginRequest, LoginResponse, AuthenticatedUserResponse
├── exception       # ApiError, InvalidCredentialsException y @RestControllerAdvice
├── security        # JwtService, filtro de autenticacion y handlers 401/403
└── service         # verificacion de credenciales y emision del token
```

## Endpoints

| Metodo | Ruta | Acceso | Descripcion |
|---|---|---|---|
| `POST` | `/auth/login` | **Publico** | Verifica credenciales y devuelve un token |
| `GET` | `/api/auth/me` | Requiere token | Devuelve el usuario y los roles del token recibido |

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

```bash
TOKEN=$(curl -s -X POST http://localhost:8084/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"operador","password":"operador123"}' | jq -r .accessToken)

curl http://localhost:8084/api/auth/me -H "Authorization: Bearer $TOKEN"

# El mismo token sirve en los otros servicios
curl http://localhost:8081/api/orders -H "Authorization: Bearer $TOKEN"
```

## Usuarios de la prueba

| Usuario | Contrasena | Roles |
|---|---|---|
| `admin` | `admin123` | `ADMIN`, `OPERADOR` |
| `operador` | `operador123` | `OPERADOR` |

Se definen en `application.yml` bajo `auth.users` y se cargan en un `InMemoryUserDetailsManager`
al arrancar; las contrasenas se cifran con BCrypt en ese momento, porque ni siquiera en memoria
conviene tenerlas en texto plano. Se pueden cambiar por variables de entorno sin tocar el codigo.

En un entorno real esto lo sustituye un directorio corporativo o un proveedor de identidad, y el
unico punto que cambia es el `UserDetailsService`: ni el controlador ni el servicio saben de
donde salen los usuarios.

## Como funciona la seguridad

**Configuracion.** Todo se declara con `SecurityFilterChain` como bean, sin
`WebSecurityConfigurerAdapter` ni `@EnableGlobalMethodSecurity`, retirados en Spring Security 6.
El control de acceso usa `authorizeHttpRequests` y el de metodos `@EnableMethodSecurity`.

**Reglas de acceso.**

```
/auth/login          publico
/actuator/health     publico          (sondas de despliegue)
/swagger-ui/**       publico          (documentacion)
/v3/api-docs/**      publico
/api/**              requiere token
/actuator/**         requiere rol ADMIN
cualquier otra ruta  requiere token
```

La ultima regla es intencional: un endpoint nuevo nace cerrado y hay que abrirlo a proposito.
Proteger solo `/api/**` y dejar el resto abierto invita a que la primera ruta que no siga esa
convencion quede expuesta sin que nadie lo note.

**Emision.** `/auth/login` delega la verificacion en el `AuthenticationManager` de Spring
Security; comparar contrasenas a mano es justo el tipo de codigo que conviene no escribir. Si
las credenciales son validas se firma un JWT HS256 con el usuario en el `subject`, los roles en
el claim `roles` y el issuer configurado.

**Validacion.** Un `OncePerRequestFilter` lee la cabecera `Authorization: Bearer <token>`,
verifica firma, emisor y vigencia, y publica la autenticacion en el contexto. Si el token falta
o es invalido **no rechaza la peticion**: deja el contexto vacio y sigue la cadena. Quien decide
es la configuracion de autorizacion, y por eso el mismo filtro convive con rutas publicas y
protegidas sin condicionales.

**Errores.** Un token ausente o invalido produce 401 y un token sin permisos 403, ambos con el
mismo cuerpo JSON que el resto de la API. Los emiten el `AuthenticationEntryPoint` y el
`AccessDeniedHandler`, no el `@RestControllerAdvice`: esas excepciones se lanzan en la cadena de
filtros y nunca llegan al `DispatcherServlet`.

**Sobre los mensajes de error.** Un usuario inexistente y una contrasena incorrecta devuelven
exactamente la misma respuesta. Distinguirlos le confirma a quien esta probando usuarios cuales
existen. Por la misma razon el log de un intento fallido no registra el usuario tecleado: un log
de autenticacion es de los primeros sitios donde alguien buscaria una contrasena escrita por
error en el campo de usuario.

## Requisitos previos

- JDK 21
- Maven 3.9 o superior

No requiere base de datos.

## Ejecutar en local

```bash
mvn clean spring-boot:run
```

Queda en `http://localhost:8084`.

## Ejecutar con Docker

```bash
docker compose up --build
```

## Pruebas

```bash
mvn test
```

`SecurityFilterChainTest` levanta el contexto con los filtros activos y recorre la cadena
completa: comprueba que `/auth/login` responde sin token, que `/api/**` responde 401 sin el, que
acepta el token recien emitido, y que rechaza uno con la firma alterada o de otro emisor.

## Documentacion de la API

- Swagger UI: http://localhost:8084/swagger-ui.html
- OpenAPI JSON: http://localhost:8084/v3/api-docs

## Errores

| `code` | HTTP | Cuando ocurre |
|---|---|---|
| `INVALID_CREDENTIALS` | 401 | Usuario o contrasena incorrectos |
| `VALIDATION_ERROR` | 400 | Falta el usuario o la contrasena |
| `MALFORMED_REQUEST` | 400 | JSON que no se puede interpretar |
| `UNAUTHORIZED` | 401 | Token ausente, vencido o invalido en una ruta protegida |
| `FORBIDDEN` | 403 | El token no tiene los permisos requeridos |
| `INTERNAL_ERROR` | 500 | Error no controlado; el detalle queda en el log |

## Variables de entorno

| Variable | Valor por defecto | Descripcion |
|---|---|---|
| `SERVER_PORT` | `8084` | Puerto HTTP |
| `JWT_SECRET` | clave de desarrollo | Clave HMAC; **debe ser identica en los cuatro servicios** |
| `JWT_ISSUER` | `transport-api` | Emisor que los demas servicios exigen |
| `JWT_EXPIRATION` | `1h` | Vigencia del token emitido |
| `ADMIN_USERNAME` / `ADMIN_PASSWORD` | `admin` / `admin123` | Usuario administrador |
| `OPERADOR_USERNAME` / `OPERADOR_PASSWORD` | `operador` / `operador123` | Usuario operador |
| `SPRING_PROFILES_ACTIVE` | (ninguno) | `docker` baja el detalle del log y marca el entorno |
| `LOG_STRUCTURED_FORMAT` | `ecs` | Formato del log JSON: `ecs`, `logstash` o `gelf` |
| `ENVIRONMENT` | `local` | Valor del campo `service.environment` del log |

Las contrasenas por defecto son para la prueba. En cualquier despliegue real se inyectan por
variable de entorno o gestor de secretos, igual que `JWT_SECRET`, que nunca deberia viajar en el
repositorio.

## Pendiente

Refresh tokens y revocacion. Hoy un token vale hasta que vence: no hay forma de invalidarlo
antes, mas que rotando la clave de firma, lo que invalida todos a la vez.
