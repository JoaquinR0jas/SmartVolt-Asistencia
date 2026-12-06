# SmartVolt API

Microservicio REST en Java 17 con Spring Boot 3.5.7, JdbcTemplate y SQLite. Guarda las
faenas, las marcas de asistencia, las solicitudes de horas extra y los usuarios que antes
vivian en Room. Valida el login, permite registro publico, recuperacion de clave y edicion
del perfil, administra las cuadrillas y da lectura de usuarios al rol SUPERVISOR; el calculo
del reporte sigue en la app Android.

Roles: `ADMIN` administra todo, `SUPERVISOR` solo consulta usuarios y cuadrillas, `CAPATAZ`
consulta su propia cuadrilla y `OBRERO` registra asistencias. El registro publico siempre crea
un OBRERO.

El contrato de endpoints y JSON esta en [`../docs/api-rest.md`](../docs/api-rest.md).

## Swagger UI

Con el backend levantado, la documentacion se abre sin token en:

| Recurso | URL |
|---|---|
| Swagger UI | `http://localhost:8080/swagger-ui.html` |
| Swagger UI alternativo | `http://localhost:8080/swagger-ui/index.html` |
| OpenAPI JSON | `http://localhost:8080/v3/api-docs` |
| OpenAPI YAML | `http://localhost:8080/v3/api-docs.yaml` |

Para probar rutas protegidas: haga login, copie el token y use **Authorize** en Swagger. Las
rutas publicas siguen funcionando sin token.

## Requisitos

- JDK 17. En este equipo: `C:\Users\juako\.jdks\jdk-17.0.20.1+1`.
- Gradle no hace falta instalarlo: el proyecto trae el wrapper 8.14.3.
- Docker y Docker Compose solo para levantar el contenedor.

## Estructura

```
backend/
  src/main/java/cl/smartvolt/api/
    controlador/   endpoints REST
    servicio/      reglas de negocio, login y cuadrillas
    repositorio/   SQL con JdbcTemplate
    modelo/        records de entrada y salida
    config/        DataSource SQLite, creacion de tablas y seguridad
    error/         JSON {"error": "..."} y codigos HTTP
  src/test/java/cl/smartvolt/api/
    ApiTest.java          faenas, asistencias y solicitudes (8 pruebas)
  Dockerfile
```

No se usa JPA ni Hibernate. `JdbcTemplate` ejecuta el SQL directamente sobre SQLite.

## Base de datos

La ruta sale de la variable `SMARTVOLT_DB_PATH`:

| Entorno | Ruta |
|---|---|
| Por defecto | `/tmp/smartvolt-usuarios.db` |
| Local | `./data/smartvolt.db` si se define explicitamente |
| Docker / Railway con volumen | `/data/smartvolt.db` |
| Render free | `/tmp/smartvolt-usuarios.db` (sin disco persistente) |

Si la carpeta o el archivo configurado no son escribibles, el backend cae automaticamente a
`/tmp/smartvolt.db` para no romper la API. `GET /api/health/db` (solo ADMIN) muestra la ruta
realmente usada, si existe la tabla `usuarios` y cuantas filas tiene, sin exponer claves.

Al arrancar se crean las tablas `faenas`, `asistencias`, `solicitudes_horas_extra` y
`usuarios` si no existen. Tambien se siembra la faena `FAENA-DEMO-01` y el administrador
inicial cuando faltan. No se cargan asistencias ni solicitudes de ejemplo.

El administrador se define con `ADMIN_NOMBRE`, `ADMIN_CORREO` y `ADMIN_CLAVE`; por defecto
es Joaquin Rojas, `joaq.rojasl@duocuc.cl` y `admin1234`. Solo se crea si el correo no existe.
`ADMIN_CLAVE` debe tener al menos 6 caracteres: si viene vacia, en blanco o mas corta, el
arranque falla con un mensaje claro en vez de sembrar una clave inutilizable.

> **Credenciales de demo:** `admin1234` es solo para presentar el proyecto. En produccion
> cambie `ADMIN_CORREO` y `ADMIN_CLAVE`, y rote la clave antes de exponer la API.
Las claves se guardan con BCrypt y los tokens de sesion (UUID) viven en memoria: al reiniciar
el backend hay que volver a iniciar sesion.

## Ejecutar en local

PowerShell, desde `backend/`:

```powershell
$env:JAVA_HOME = "C:\Users\juako\.jdks\jdk-17.0.20.1+1"
$env:SMARTVOLT_DB_PATH = "./data/smartvolt.db"

.\gradlew.bat test
.\gradlew.bat bootRun
```

El servicio queda en `http://localhost:8080`.

Tambien se puede generar el jar y ejecutarlo:

```powershell
.\gradlew.bat bootJar
java -jar build\libs\smartvolt-api.jar
```

Para iniciar sesion con el administrador sembrado:

```powershell
Invoke-RestMethod -Method Post http://localhost:8080/api/auth/login `
  -ContentType "application/json" `
  -Body '{"correo":"joaq.rojasl@duocuc.cl","clave":"admin1234"}'
```

## Variables de entorno

| Variable | Por defecto | Uso |
|---|---|---|
| `SMARTVOLT_DB_PATH` | `/tmp/smartvolt-usuarios.db` | Archivo SQLite. En Docker con volumen: `/data/smartvolt.db`. Si no es escribible se usa `/tmp/smartvolt.db`. |
| `PORT` | `8080` | Puerto HTTP. Render y Railway lo asignan solos. |
| `ADMIN_NOMBRE` | `Joaquin Rojas` | Nombre del administrador inicial. |
| `ADMIN_CORREO` | `joaq.rojasl@duocuc.cl` | Correo del administrador inicial. |
| `ADMIN_CLAVE` | `admin1234` | Clave del administrador inicial (minimo 6). |
| `FAENA_DEFAULT` | `FAENA-DEMO-01` | Faena que se crea y se asigna a los usuarios nuevos. |
| `SESION_HORAS` | `12` | Horas de validez de un token de sesion. |

## Docker

Desde la raiz del repositorio:

```powershell
docker compose up --build
```

El compose construye `backend/Dockerfile`, publica `8080:8080` y monta el volumen nombrado
`smartvolt-data` en `/data`, para que la base sobreviva a los reinicios. El contexto de build
es la raiz del repositorio, igual que en Render y Railway. Para construir la imagen a mano:

```powershell
docker build -f backend/Dockerfile -t smartvolt-api .
docker run --rm -p 8080:8080 -v smartvolt-data:/data smartvolt-api
```

Para detenerlo sin borrar datos:

```powershell
docker compose down
```

Para borrar tambien el volumen:

```powershell
docker compose down -v
```

El contenedor usa `eclipse-temurin:17-jdk-alpine` para compilar y
`eclipse-temurin:17-jre-alpine` para ejecutar. Corre como usuario sin privilegios.

## Endpoints

| Metodo | Ruta | Descripcion |
|---|---|---|
| GET | `/api/health` | `{"status":"ok"}` |
| GET | `/api/health/db` | Ruta SQLite, si existe `usuarios` y su conteo (sin claves) |
| GET | `/api/faenas/{siteId}` | Faena o 404 |
| PUT | `/api/faenas/{siteId}` | Crea o reemplaza la faena (solo ADMIN, Bearer) |
| GET | `/api/asistencias?siteId=&workerId=` | Marcas, mas recientes primero |
| POST | `/api/asistencias` | Crea una marca; id repetido da 409 |
| GET | `/api/solicitudes?siteId=&workerId=` | Solicitudes, mas recientes primero |
| POST | `/api/solicitudes` | Crea una solicitud |
| PATCH | `/api/solicitudes/{approvalId}` | Aprueba, rechaza o cancela |
| POST | `/api/auth/login` | Login con correo y clave; devuelve token UUID |
| POST | `/api/auth/registro` | Registro publico; crea OBRERO y devuelve token (201) |
| POST | `/api/auth/recuperar` | Genera clave temporal; mensaje generico si el correo no existe |
| PUT | `/api/auth/perfil` | Actualiza nombre, correo y clave opcional del propio usuario (Bearer) |
| POST | `/api/auth/logout` | Cierra la sesion (Bearer); responde 204 |
| GET | `/api/auth/me` | Usuario del token (Bearer) |
| GET | `/api/usuarios?rol=&capatazId=` | Lista de usuarios (ADMIN y SUPERVISOR, lectura) |
| POST | `/api/usuarios` | Crea OBRERO, CAPATAZ o SUPERVISOR (solo ADMIN) |
| PUT | `/api/usuarios/{id}` | Actualiza un usuario (solo ADMIN) |
| DELETE | `/api/usuarios/{id}` | Baja logica: `activo=false` (solo ADMIN) |
| GET | `/api/usuarios/cuadrilla/{capatazId}` | Obreros del capataz (ADMIN, SUPERVISOR o ese CAPATAZ) |

Los filtros `siteId` y `workerId` son opcionales y se pueden combinar.

### Ejemplos curl

```bash
curl http://localhost:8080/api/health

curl http://localhost:8080/api/faenas/FAENA-DEMO-01

# Requiere el token de un ADMIN
curl -X PUT http://localhost:8080/api/faenas/FAENA-DEMO-01 \
  -H "Authorization: Bearer TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "siteId": "FAENA-DEMO-01",
    "name": "Faena Andes",
    "address": "Camino a Farellones km 12, Lo Barnechea",
    "latitude": -33.35,
    "longitude": -70.52,
    "radiusMeters": 300,
    "perimeterVersion": 2,
    "active": true
  }'

curl -X POST http://localhost:8080/api/asistencias \
  -H "Content-Type: application/json" \
  -d '{
    "id": "A-CURL-01",
    "workerId": "OP-001",
    "siteId": "FAENA-DEMO-01",
    "timestampMillis": 1793617200000,
    "type": "CHECK_IN",
    "latitude": -33.35,
    "longitude": -70.52,
    "accuracyMeters": 5.0,
    "beaconId": "BEACON-01",
    "rssi": -60,
    "mockSignal": false,
    "syncState": "SYNCED"
  }'

curl "http://localhost:8080/api/asistencias?siteId=FAENA-DEMO-01&workerId=OP-001"

curl -X POST http://localhost:8080/api/solicitudes \
  -H "Content-Type: application/json" \
  -d '{
    "approvalId": "OT-CURL-01",
    "workerId": "OP-001",
    "siteId": "FAENA-DEMO-01",
    "dateMillis": 1793847600000,
    "authorizedStartMillis": 1793912400000,
    "authorizedEndMillis": 1793919600000,
    "approverRole": "ADMIN",
    "approverId": "",
    "status": "PENDIENTE",
    "reason": "Apoyo en cierre de turno",
    "decisionNote": null,
    "createdAtMillis": 1793920200000
  }'

curl -X PATCH http://localhost:8080/api/solicitudes/OT-CURL-01 \
  -H "Content-Type: application/json" \
  -d '{"status":"APROBADA","approverId":"ADM-003","decisionNote":"Aprobada"}'

# Login del administrador y consulta de usuarios con el token
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"correo":"joaq.rojasl@duocuc.cl","clave":"admin1234"}'

curl http://localhost:8080/api/usuarios \
  -H "Authorization: Bearer TOKEN"

curl http://localhost:8080/api/health/db

curl -X POST http://localhost:8080/api/auth/registro \
  -H "Content-Type: application/json" \
  -d '{"nombre":"Ana Perez","correo":"ana@smartvolt.cl","clave":"clave123"}'

curl -X POST http://localhost:8080/api/auth/recuperar \
  -H "Content-Type: application/json" \
  -d '{"correo":"ana@smartvolt.cl"}'

curl -X PUT http://localhost:8080/api/auth/perfil \
  -H "Authorization: Bearer TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"nombre":"Ana Perez","correo":"ana.nueva@smartvolt.cl","clave":"nueva1234"}'
```

En PowerShell se puede usar `curl.exe` con los mismos argumentos. Si se usa el alias
`curl` de PowerShell, hay que escribir el cuerpo en una variable y pasarlo con `-Body`.

### Errores

Todos los errores devuelven `{"error": "mensaje"}`:

| Codigo | Caso |
|---|---|
| 400 | Datos faltantes, formato invalido o estado no permitido |
| 401 | Sin token, token vencido o credenciales incorrectas |
| 403 | El rol del usuario no permite la accion |
| 404 | Faena, solicitud o usuario inexistente |
| 409 | `id` de asistencia, `approvalId` o correo repetido |
| 500 | Fallo interno |

## Pruebas

```powershell
$env:JAVA_HOME = "C:\Users\juako\.jdks\jdk-17.0.20.1+1"
.\gradlew.bat test
```

`ApiTest` usa `@SpringBootTest` y `MockMvc` con un archivo SQLite temporal creado con
`Files.createTempFile`. Son 8 pruebas y cubren faena GET/PUT (incluido el 409 cuando la
version del perimetro baja), asistencia POST/GET con filtros y orden, solicitud POST/PATCH,
duplicados 409, recursos inexistentes 404, metodo 405, tipo de contenido 415 y 401 sin token.

## Despliegue

### Render

El archivo `render.yaml` de la raiz define un Web Service Docker en el plan free, sin disco
persistente, con `JAVA_TOOL_OPTIONS`, `SMARTVOLT_DB_PATH`, `ADMIN_NOMBRE`, `ADMIN_CORREO`
y `ADMIN_CLAVE`. Pasos:

1. Subir el repositorio a GitHub.
2. En Render, elegir **New > Blueprint** y apuntar al repositorio.
3. Render lee `render.yaml` y construye `backend/Dockerfile`.
4. Verificar `https://NOMBRE.onrender.com/api/health`.
5. Si falla el login o la lista de usuarios, abrir
   `https://NOMBRE.onrender.com/api/health/db` para ver la ruta SQLite, si existe la tabla
   `usuarios` y cuantas filas sembro el backend.

En el plan gratuito el servicio se suspende y no ofrece disco, asi que la base se reinicia en
cada despliegue o suspension. Al arrancar se vuelven a crear solo la faena por defecto y el
administrador inicial; no hay datos de ejemplo. Si la ruta configurada no es escribible, el
backend usa `/tmp/smartvolt.db` y `health/db` muestra la ruta efectiva.

### Railway

1. Crear un proyecto en Railway y conectar el repositorio.
2. Railway detecta `railway.json` y construye `backend/Dockerfile`.
3. Agregar un volumen montado en `/data`.
4. Definir `SMARTVOLT_DB_PATH=/data/smartvolt.db` y, si se desea, `ADMIN_NOMBRE`,
   `ADMIN_CORREO` y `ADMIN_CLAVE`.
5. Generar el dominio publico y probar `/api/health`.

### Vercel

Vercel no sirve para este backend: no ejecuta un contenedor Java persistente y no ofrece un
volumen para el archivo SQLite. Para produccion usar Render o Railway. Para pruebas locales,
el telefono puede apuntar a la IP del PC en la misma red, por ejemplo
`http://192.168.1.10:8080/`.
