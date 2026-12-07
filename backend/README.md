# Svolt API

Microservicio REST en Java 17 con Spring Boot 3.5.7, JdbcTemplate y SQLite. Es el backend
opcional de sincronizacion de la app Android Svolt.

La app es la fuente de verdad: el login, las cuentas, las claves y la administracion viven en
Room, dentro del telefono. El backend no autentica usuarios ni recibe tokens. Recibe lotes de
usuarios saneados, marcas y solicitudes, y entrega la faena.

> **Las claves nunca llegan al backend.** La tabla `usuarios` solo tiene id, nombre, correo,
> rol, faenaId, capatazId, activo y creadoMillis. No hay columnas para clave, hash ni PIN. Si
> un cliente envia `clave`, `claveHash` o `pin`, esos campos se ignoran.

El contrato completo esta en [`../docs/api-rest.md`](../docs/api-rest.md).

## Endpoints

| Metodo | Ruta | Uso |
|---|---|---|
| GET | `/api/health` | `{"status":"ok"}` |
| GET | `/api/faenas/{siteId}` | Faena o 404 |
| GET | `/api/usuarios` | Lista ordenada de perfiles saneados |
| POST | `/api/sync/usuarios` | Upsert idempotente de perfiles saneados |
| GET | `/api/asistencias?siteId=&workerId=` | Marcas con nombre y fecha legible |
| POST | `/api/sync/marcas` | Lote idempotente de marcas |
| GET | `/api/solicitudes?siteId=&workerId=` | Solicitudes con nombre y fechas legibles |
| POST | `/api/sync/solicitudes` | Lote idempotente de solicitudes |
| PUT | `/api/sync/faena` | Guarda la faena completa |

Los endpoints de lectura no exponen claves. Las marcas y solicitudes resuelven el nombre del
trabajador con `LEFT JOIN usuarios`; si el perfil aun no se sincronizo, usan el `workerId`.

## Datos de demostracion

Al arrancar, si faltan, se siembran:

- La faena `FAENA-DEMO-01`.
- Los perfiles `ADM-001` (Joaquin Rojas), `CAP-001` (Julian Silva) y `OBR-001` (Valentina
  Vargas), sin claves.

Asi `/api/usuarios` no aparece vacio antes de la primera sincronizacion de la app. La app
puede actualizar esos perfiles con `POST /api/sync/usuarios`; el backend no sobrescribe datos
existentes con la semilla.

## Ejecutar en local

```powershell
$env:JAVA_HOME = "C:\Users\juako\.jdks\jdk-17.0.20.1+1"
cd backend
.\gradlew.bat test bootJar
java -jar build\libs\smartvolt-api.jar
```

Comprobar:

```powershell
Invoke-RestMethod http://localhost:8080/api/health
Invoke-RestMethod http://localhost:8080/api/usuarios
Invoke-RestMethod http://localhost:8080/api/asistencias
Invoke-RestMethod http://localhost:8080/api/solicitudes
```

Swagger:

```text
http://localhost:8080/swagger-ui/index.html
http://localhost:8080/v3/api-docs
```

## Variables de entorno

| Variable | Por defecto | Uso |
|---|---|---|
| `SMARTVOLT_DB_PATH` | `/tmp/smartvolt.db` | Archivo SQLite. En Docker/Railway: `/data/smartvolt.db`. |
| `PORT` | `8080` | Puerto HTTP. Render lo asigna solo. |
| `FAENA_DEFAULT` | `FAENA-DEMO-01` | Faena sembrada al arrancar. |

## Docker

```powershell
docker compose up --build -d
```

El compose publica `8080:8080` y monta el volumen `smartvolt-data` en `/data`. La imagen usa
`eclipse-temurin:17-jdk-alpine` para compilar y `eclipse-temurin:17-jre-alpine` para ejecutar.

Docker no estaba disponible en el entorno donde se preparo esta entrega, asi que los archivos
se validaron pero el contenedor no se levanto alli. La alternativa es `run-backend.bat`.

## Pruebas

```powershell
$env:JAVA_HOME = "C:\Users\juako\.jdks\jdk-17.0.20.1+1"
.\gradlew.bat clean test bootJar --no-daemon
```

`ApiTest` usa `@SpringBootTest` y `MockMvc` con SQLite temporal. Son 14 pruebas: salud, faena,
perfiles demo sin claves, sincronizacion e idempotencia de usuarios, asistencias y solicitudes
con nombre y fecha, lotes de marcas y solicitudes, guardado de faena, error 400 y 404.

## Render

`render.yaml` define un Web Service Docker en el plan free, sin disco persistente. Pasos:

1. Subir el repositorio a GitHub.
2. En Render, abrir el servicio y usar **Manual Deploy > Deploy latest commit**.
3. Verificar `https://smartvolt-api-joaquin.onrender.com/api/health`.
4. Abrir `/api/usuarios`, `/api/asistencias` y `/api/solicitudes`.

En el plan free la base se reinicia con cada despliegue o suspension. Al arrancar se vuelven
a crear la faena demo y los tres perfiles seguros; los datos que haya enviado la app se
recuperan en la siguiente sincronizacion.
