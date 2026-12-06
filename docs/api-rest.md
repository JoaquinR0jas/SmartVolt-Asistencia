# API REST de SmartVolt

Microservicio en Java con Spring Boot y SQLite. Se levanta con Docker Compose y expone
la API en el puerto 8080. La app Android consume esta API con Retrofit y guarda una copia
local en Room. El backend valida el login, permite registrarse y recuperar la clave,
administra usuarios y cuadrillas y responde consultas de solo lectura para el rol SUPERVISOR;
el cálculo del reporte se hace en el teléfono.

## Roles

| Rol | Alcance en el backend |
|---|---|
| `ADMIN` | Acceso total: crea, edita y da de baja usuarios; consulta usuarios y cuadrillas. |
| `SUPERVISOR` | Solo lectura: lista usuarios y consulta cualquier cuadrilla. No crea, edita ni da de baja usuarios. |
| `CAPATAZ` | Consulta su propia cuadrilla. No administra usuarios. |
| `OBRERO` | Registra asistencias y consulta sus datos. No administra usuarios. |

El registro público siempre crea un `OBRERO`. El panel y el reporte son pantallas de la app;
el backend solo aporta los datos de usuarios y cuadrillas que esas pantallas necesitan.
Editar la faena (`PUT /api/faenas/{siteId}`) exige `Bearer` de `ADMIN`; el `SUPERVISOR`
puede leerla pero no cambiarla.

## Direcciones

| Uso | URL base |
|---|---|
| Backend en el PC | `http://localhost:8080/` |
| Emulador Android | `http://10.0.2.2:8080/` |
| Teléfono en la misma red | `http://IP_DEL_PC:8080/` |
| Producción | La URL que entrega Render o Railway |

## Documentacion interactiva (Swagger UI)

La API se puede revisar y probar desde el navegador. La documentacion es publica: no hay que
enviar token para abrirla. Las rutas protegidas si piden el Bearer al ejecutarlas.

| Recurso | URL |
|---|---|
| Swagger UI | `http://localhost:8080/swagger-ui.html` |
| Swagger UI alternativo | `http://localhost:8080/swagger-ui/index.html` |
| OpenAPI JSON | `http://localhost:8080/v3/api-docs` |
| OpenAPI YAML | `http://localhost:8080/v3/api-docs.yaml` |

Pasos para probar una ruta protegida:

1. Ejecutar `POST /api/auth/login` con un correo y clave validos.
2. Copiar el `token` de la respuesta.
3. Presionar **Authorize**, pegar el token y confirmar.
4. Ejecutar la operacion; Swagger agrega `Authorization: Bearer <token>`.

## Endpoints

### Salud

`GET /api/health`

```json
{ "status": "ok" }
```

`GET /api/health/db` con `Authorization: Bearer <token>` (solo ADMIN)

Diagnóstico de la base SQLite, pensado para verificar Render. Devuelve la ruta real del
archivo, si la tabla `usuarios` existe y cuántas filas tiene. No expone claves ni hashes.

```json
{
  "ruta": "/tmp/smartvolt-usuarios.db",
  "tablaUsuarios": true,
  "usuarios": 4
}
```

### Faena

`GET /api/faenas/{siteId}`

Devuelve la faena o 404 si no existe.

```json
{
  "siteId": "FAENA-DEMO-01",
  "name": "Faena Andes",
  "address": "Camino a Farellones km 12, Lo Barnechea",
  "latitude": -33.35,
  "longitude": -70.52,
  "radiusMeters": 300,
  "perimeterVersion": 1,
  "active": true
}
```

`PUT /api/faenas/{siteId}` con `Authorization: Bearer <token>` (solo ADMIN)

Guarda o reemplaza la faena. El cuerpo tiene los mismos campos. Devuelve la faena
guardada. Si ya existía, el backend conserva o incrementa `perimeterVersion` según
lo que venga en el cuerpo. Sin token responde 401 y con un rol distinto de ADMIN, 403.

### Asistencias

`GET /api/asistencias?siteId=FAENA-DEMO-01&workerId=OP-001`

Los dos parámetros son opcionales. Sin filtros devuelve todas las marcas, ordenadas
por `timestampMillis` de mayor a menor.

```json
[
  {
    "id": "A-01",
    "workerId": "OP-001",
    "siteId": "FAENA-DEMO-01",
    "timestampMillis": 1793865600000,
    "type": "CHECK_IN",
    "latitude": -33.35,
    "longitude": -70.52,
    "accuracyMeters": 5.0,
    "beaconId": "BEACON-01",
    "rssi": -60,
    "mockSignal": false,
    "syncState": "SYNCED"
  }
]
```

`POST /api/asistencias`

Crea una marca. El `id` lo genera la app. Si el id ya existe, responde 409.

### Solicitudes de horas extra

`GET /api/solicitudes?siteId=FAENA-DEMO-01&workerId=OP-001`

Los dos parámetros son opcionales. Devuelve las solicitudes ordenadas por
`createdAtMillis` de mayor a menor.

```json
[
  {
    "approvalId": "OT-01",
    "workerId": "OP-001",
    "siteId": "FAENA-DEMO-01",
    "dateMillis": 1793836800000,
    "authorizedStartMillis": 1793901600000,
    "authorizedEndMillis": 1793908800000,
    "approverRole": "ADMIN",
    "approverId": "ADM-003",
    "status": "APROBADA",
    "reason": "Apoyo en cierre de turno",
    "decisionNote": "Aprobada",
    "createdAtMillis": 1793912400000
  }
]
```

`POST /api/solicitudes`

Crea una solicitud. El `approvalId` lo genera la app.

`PATCH /api/solicitudes/{approvalId}`

```json
{
  "status": "APROBADA",
  "approverId": "ADM-003",
  "decisionNote": "Aprobada"
}
```

Estados permitidos: `PENDIENTE`, `APROBADA`, `RECHAZADA`, `CANCELADA`.

### Autenticación

`POST /api/auth/login`

```json
{ "correo": "joaq.rojasl@duocuc.cl", "clave": "admin1234" }
```

Respuesta 200:

```json
{
  "token": "uuid",
  "usuario": {
    "id": "ADM-001",
    "nombre": "Joaquin Rojas",
    "correo": "joaq.rojasl@duocuc.cl",
    "rol": "ADMIN",
    "faenaId": "FAENA-DEMO-01",
    "capatazId": null,
    "activo": true
  }
}
```

Con correo o clave incorrectos responde 401 con `{"error": "Correo o clave incorrectos"}`.

`POST /api/auth/registro`

Registro público. El rol siempre es `OBRERO`, la faena se asigna automáticamente y la
respuesta incluye un token listo para usar.

```json
{ "nombre": "Ana Pérez", "correo": "ana@smartvolt.cl", "clave": "clave123" }
```

Responde 201:

```json
{
  "token": "uuid",
  "usuario": {
    "id": "USR-ABC123",
    "nombre": "Ana Pérez",
    "correo": "ana@smartvolt.cl",
    "rol": "OBRERO",
    "faenaId": "FAENA-DEMO-01",
    "capatazId": null,
    "activo": true
  }
}
```

Valida nombre de 3 a 80 caracteres, correo con formato válido, correo único y clave de al
menos 6 caracteres. Un correo repetido responde 409.

`POST /api/auth/recuperar`

```json
{ "correo": "ana@smartvolt.cl" }
```

Genera una clave temporal de 10 caracteres, la guarda con BCrypt y la devuelve para la demo.
Si el correo no existe o la cuenta está inactiva, responde 200 con el mismo mensaje genérico
y `claveTemporal` vacía, sin revelar si la cuenta existe:

```json
{
  "mensaje": "Si el correo esta registrado, se genero una clave temporal.",
  "claveTemporal": "K7M2P9QX4T"
}
```

`PUT /api/auth/perfil` con `Authorization: Bearer <token>`

Actualiza el propio usuario. `clave` es opcional: si se omite o viene vacía, se conserva la
actual. Conserva rol, faena, capataz y estado.

```json
{
  "nombre": "Ana Pérez",
  "correo": "ana.nueva@smartvolt.cl",
  "clave": "nueva1234"
}
```

Responde 200 con el usuario actualizado (sin `claveHash`). Valida nombre, correo único y
clave mínima de 6 caracteres.

`POST /api/auth/logout` con `Authorization: Bearer <token>` invalida el token y responde 204.

`GET /api/auth/me` con `Authorization: Bearer <token>` devuelve el usuario de la sesión.

Los tokens son UUID y viven en memoria: al reiniciar el backend hay que volver a iniciar sesión.

### Usuarios y cuadrillas

Todas las rutas de usuarios exigen `Authorization: Bearer <token>`. Sin token o con un token
vencido responden 401; si el rol no corresponde, 403.

`GET /api/usuarios?rol=&capatazId=` (ADMIN y SUPERVISOR, solo lectura)

Lista los usuarios. Los filtros `rol` (`ADMIN`, `SUPERVISOR`, `CAPATAZ`, `OBRERO`) y
`capatazId` son opcionales y se pueden combinar. El SUPERVISOR puede consultar la lista,
pero no modificarla.

`GET /api/usuarios/cuadrilla/{capatazId}` (ADMIN, SUPERVISOR o ese mismo CAPATAZ)

Devuelve los OBRERO cuyo `capatazId` coincide. El SUPERVISOR puede consultar cualquier
cuadrilla; un CAPATAZ solo la suya.

`POST /api/usuarios` (solo ADMIN)

```json
{
  "nombre": "Pedro Obrero",
  "correo": "pedro@smartvolt.cl",
  "clave": "obrero123",
  "rol": "OBRERO",
  "capatazId": "USR-ABC123"
}
```

Permite crear `OBRERO`, `CAPATAZ` o `SUPERVISOR`; `ADMIN` no se puede crear por esta vía.
Para un CAPATAZ o SUPERVISOR, `capatazId` debe ser `null`; para un OBRERO es obligatorio y
debe apuntar a un CAPATAZ existente. Responde 201 con el usuario creado, sin clave ni hash.

`PUT /api/usuarios/{id}` (solo ADMIN)

Actualiza `nombre`, `correo`, `rol`, `capatazId`, `activo` y, opcionalmente, `clave`. Los campos
nulos conservan el valor actual. El rol puede ser `OBRERO`, `CAPATAZ` o `SUPERVISOR`; cambiar a
`ADMIN` no está permitido por esta vía. Solo un OBRERO puede tener `capatazId`.

`DELETE /api/usuarios/{id}` (solo ADMIN)

Baja lógica: deja `activo=false` y devuelve el usuario actualizado.

El JSON de usuario nunca incluye `claveHash`:

```json
{
  "id": "USR-ABC123",
  "nombre": "Pedro Obrero",
  "correo": "pedro@smartvolt.cl",
  "rol": "OBRERO",
  "faenaId": "FAENA-DEMO-01",
  "capatazId": "USR-CAP456",
  "activo": true
}
```

## Errores

Los errores devuelven un JSON simple:

```json
{ "error": "La faena no existe" }
```

Códigos usados: 400 para datos inválidos, 401 para credenciales o token inválidos, 403 para
rol insuficiente, 404 para recurso inexistente, 409 para duplicados y 500 para fallos internos.

## Consumo desde la app Android

La app usa Retrofit 2.11 con Gson. La URL base está en `BuildConfig.API_BASE_URL` y se
configura con la propiedad Gradle `smartvoltApiUrl`:

```powershell
# Por defecto en debug: http://10.0.2.2:8080/
.\gradlew.bat assembleDebug

# Teléfono físico en la misma red del PC
.\gradlew.bat assembleDebug -PsmartvoltApiUrl=http://192.168.1.36:8080/

# Release contra Render o Railway (HTTPS)
.\gradlew.bat assembleRelease -PsmartvoltApiUrl=https://mi-servicio.onrender.com/
```

El valor por defecto de release es `https://smartvolt-api.onrender.com/` y debe reemplazarse
por la URL real. En debug se permite HTTP local mediante `app/src/debug/AndroidManifest.xml`.
Para la demo, el manifiesto principal también permite HTTP, así que el APK firmado puede apuntar
a `http://IP_DEL_PC:8080/`. En producción se recomienda volver a `usesCleartextTraffic=false`.

### URL del servidor sin recompilar

El login tiene el botón **Servidor**. La URL se guarda en `SharedPreferences`
(`smartvolt_servidor`) y un interceptor de OkHttp reescribe esquema, host y puerto de las
llamadas al backend SmartVolt, conservando path y query params. El diálogo permite probar la
URL con `GET /api/health` antes de guardarla. Si no hay URL guardada se usa
`BuildConfig.API_BASE_URL`. Open-Meteo usa un cliente Retrofit aparte y no pasa por el
interceptor.

| Uso | URL |
|---|---|
| Emulador | `http://10.0.2.2:8080/` |
| Teléfono en la misma red | `http://IP_DEL_PC:8080/` |
| Producción | `https://smartvolt-api-joaquin.onrender.com/` |

### Probar contra el backend local

```powershell
cd backend
$env:JAVA_HOME = "C:\Users\juako\.jdks\jdk-17.0.20.1+1"
.\gradlew.bat bootRun
```

En otra terminal, verificar la salud e iniciar sesión con el administrador:

```powershell
Invoke-RestMethod http://localhost:8080/api/health
Invoke-RestMethod -Method Post http://localhost:8080/api/auth/login `
  -ContentType "application/json" `
  -Body '{"correo":"joaq.rojasl@duocuc.cl","clave":"admin1234"}'
```

Luego instalar el APK debug en el emulador `smartvolt`:

```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

La app abre en `http://10.0.2.2:8080/` y las pantallas muestran indicador de carga, error de
red y botón de reintento si el backend no responde. Para un teléfono físico se reemplaza la
URL con la IP del PC y ambos equipos deben estar en la misma red.

### Probar contra la URL publicada

```powershell
.\gradlew.bat assembleRelease -PsmartvoltApiUrl=https://mi-servicio.onrender.com/
```

El APK firmado queda en `app/build/outputs/apk/release/app-release.apk`. El release actual se
copió a `C:\Users\juako\Desktop\SmartVolt-Asistencia.apk`.

## Base de datos

SQLite, un archivo `.db`. La ruta se configura con `SMARTVOLT_DB_PATH`; por defecto es
`/tmp/smartvolt-usuarios.db`. En Docker se puede montar un volumen en `/data` y usar
`/data/smartvolt.db`. Si la ruta configurada no es escribible, el backend cae a
`/tmp/smartvolt.db` para no romper la API. Las tablas son:

- `faenas`
- `asistencias`
- `solicitudes_horas_extra`
- `usuarios`

El backend crea las tablas al arrancar y siembra la faena por defecto y el administrador
inicial si no existen. No se cargan marcas ni solicitudes de ejemplo. `GET /api/health/db`
exige Bearer de ADMIN y muestra la ruta realmente usada, si existe la tabla `usuarios` y su conteo.

## Persistencia local (Room)

La app mantiene una caché Room en `smartvolt_cache.db` con las tablas `faenas`, `asistencias`,
`solicitudes` y `usuarios`. La lógica está en `RepositorioConCache`:

- **Lectura:** intenta el backend, guarda la respuesta en Room y la devuelve con
  `usandoCache=false`. Si la red falla, lee Room y marca `usandoCache=true`.
- **Escritura:** envía al backend y replica el resultado en Room.
- **UI:** cuando `usandoCache` es verdadero, las pantallas muestran la tarjeta
  "Mostrando datos guardados".

Room se configura con KSP (`androidx.room:room-compiler`) y `AppDatabase.crear(context)`.
`Contenedor.iniciar(context)` se llama en `MainActivity` y arma el repositorio con caché.
La base se crea con `fallbackToDestructiveMigration` porque es una caché, no la fuente de
verdad.

## API externa (Open-Meteo)

`ClimaApiCliente` crea un Retrofit separado con base `https://api.open-meteo.com/` y consume:

```
GET v1/forecast?latitude=-33.35&longitude=-70.52
    &current=temperature_2m,wind_speed_10m,precipitation&timezone=auto
```

`ClimaRepositorioRemoto` mapea `current` y `current_units` al modelo `Clima`.
`InicioViewModel` pide el clima con las coordenadas de la faena y `InicioView` muestra la
tarjeta "Clima en la faena" con temperatura, viento y precipitación. Si falla, se muestra
"No se pudo cargar el clima" y el resto del inicio sigue funcionando.

## Pruebas y cobertura

```powershell
$env:JAVA_HOME = "C:\Users\juako\.jdks\jdk-17.0.20.1+1"
.\gradlew.bat testDebugUnitTest assembleRelease `
  -PsmartvoltApiUrl=https://smartvolt-api-joaquin.onrender.com/ `
  --no-configuration-cache --console=plain
.\gradlew.bat jacocoTestReport --no-configuration-cache --console=plain
```

- 20 pruebas en total: 12 de app con JUnit 4 y 8 de backend con Spring Boot Test.
- JaCoCo mide `viewmodel/`, `datos/`, `modelo/` y `util/`; excluye `ui/`, `MainActivity`,
  `AppNavHost`, `BuildConfig`, `R`, clases generadas por Room/KSP y `ReportePdf`.
- Resultado: 7,01 % de líneas y 4,49 % de ramas. No alcanza el 80 % del EFT porque el conjunto se redujo a 20 pruebas por decisión de alcance.
- Reporte HTML: `app/build/reports/jacoco/jacocoTestReport/html/index.html`.

## Firma de la entrega

`app/smartvolt-release.jks` y `keystore.properties` están versionados en el repositorio:

| Dato | Valor |
|---|---|
| Alias | `smartvolt` |
| Claves | En `keystore.properties`, que acompaña al `.jks` en la entrega |

El APK de entrega se copia a `C:\Users\juako\Desktop\SmartVolt-Asistencia.apk` y a
`entrega/SmartVolt-Asistencia.apk`.
