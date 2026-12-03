# API REST de SmartVolt

Microservicio en Java con Spring Boot y SQLite. Se levanta con Docker Compose y expone
la API en el puerto 8080. La app Android consume esta API con Retrofit y guarda una copia
local en Room. El backend valida el login, el registro, la recuperación y el perfil, y
administra usuarios y cuadrillas; el cálculo del reporte se hace en el teléfono.

## Direcciones

| Uso | URL base |
|---|---|
| Backend en el PC | `http://localhost:8080/` |
| Emulador Android | `http://10.0.2.2:8080/` |
| Teléfono en la misma red | `http://IP_DEL_PC:8080/` |
| Producción | La URL que entrega Render o Railway |

## Roles y permisos

| Acción | ADMIN | SUPERVISOR | CAPATAZ | OBRERO |
|---|---|---|---|---|
| Login, recuperar y editar su perfil | Sí | Sí | Sí | Sí |
| Ver panel de faena | Sí | Sí | Sí | No |
| Ver registro del mes | Sí | Sí | No | No |
| Ver usuarios | Sí | Sí (lectura) | No | No |
| Crear/editar/desactivar usuarios | Sí | No | No | No |
| Editar la faena | Sí | No | No | No |
| Ver su cuadrilla | No | No | Sí | No |
| Crear solicitudes de horas extra | Sí | No | No | Sí |
| Aprobar/rechazar horas extra | Sí | No | No | No |

El registro público siempre crea un OBRERO. El administrador puede crear cuentas OBRERO,
CAPATAZ o SUPERVISOR desde la app.

## Endpoints

### Salud

`GET /api/health`

```json
{ "status": "ok" }
```

`GET /api/health/db` es un diagnóstico adicional que devuelve la ruta de SQLite y si la tabla
`usuarios` existe. Sirve para verificar el disco persistente en Render.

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

`PUT /api/faenas/{siteId}`

Guarda o reemplaza la faena. El cuerpo tiene los mismos campos. Devuelve la faena
guardada. Si ya existía, el backend conserva o incrementa `perimeterVersion` según
lo que venga en el cuerpo.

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

```json
{ "nombre": "Camila Rojas", "correo": "camila@smartvolt.cl", "clave": "clave123" }
```

Responde 201 con `{ "token", "usuario" }` y crea la cuenta con rol OBRERO.

`POST /api/auth/recuperar`

```json
{ "correo": "camila@smartvolt.cl" }
```

```json
{ "mensaje": "Si el correo existe, se generó una clave temporal.", "claveTemporal": "SV-123456" }
```

La respuesta es genérica si el correo no existe. Para la demo, la app muestra la clave temporal
cuando viene en la respuesta.

`PUT /api/auth/perfil` (Bearer)

```json
{ "nombre": "Camila Rojas Díaz", "correo": "camila@smartvolt.cl", "clave": "nueva123" }
```

`clave` es opcional. Devuelve el usuario actualizado y la app reemplaza `Sesion.usuario`.

`POST /api/auth/logout` con `Authorization: Bearer <token>` invalida el token y responde 204.

`GET /api/auth/me` con `Authorization: Bearer <token>` devuelve el usuario de la sesión.

Los tokens son UUID y viven en memoria: al reiniciar el backend hay que volver a iniciar sesión.

### Usuarios y cuadrillas

Todas las rutas de usuarios exigen `Authorization: Bearer <token>`. Sin token o con un token
vencido responden 401; si el rol no corresponde, 403.

`GET /api/usuarios?rol=&capatazId=` (ADMIN o SUPERVISOR)

Lista los usuarios. Los filtros `rol` (`ADMIN`, `SUPERVISOR`, `CAPATAZ`, `OBRERO`) y
`capatazId` son opcionales y se pueden combinar. El supervisor solo consulta.

`GET /api/usuarios/cuadrilla/{capatazId}` (ADMIN, SUPERVISOR o ese mismo CAPATAZ)

Devuelve los OBRERO cuyo `capatazId` coincide.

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

Permite crear `OBRERO`, `CAPATAZ` o `SUPERVISOR`. Para CAPATAZ y SUPERVISOR, `capatazId` debe
ser `null`; para un OBRERO es obligatorio y debe apuntar a un CAPATAZ existente. Responde 201
con el usuario creado, sin clave ni hash.

`PUT /api/usuarios/{id}` (solo ADMIN)

Actualiza `nombre`, `correo`, `rol`, `capatazId`, `activo` y, opcionalmente, `clave`. Los campos
nulos conservan el valor actual.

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
configura con la propiedad Gradle `smartvoltApiUrl`. Además, el botón **Servidor** del login
permite editar, probar (`GET /api/health`) y guardar la URL en `SharedPreferences`
(`smartvolt_servidor`). Un interceptor de OkHttp reescribe scheme, host y puerto de las
llamadas al backend; el resto de la URL (path y query) se conserva. Open-Meteo usa otro
cliente y no pasa por ese interceptor.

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
.\gradlew.bat assembleRelease `
  -PsmartvoltApiUrl=https://smartvolt-api-joaquin.onrender.com/
```

El APK firmado queda en `app/build/outputs/apk/release/app-release.apk`. El release actual se
copió a `C:\Users\juako\Desktop\SmartVolt-Asistencia.apk` y a `entrega/SmartVolt-Asistencia.apk`.
Si la URL cambia, también se puede editar desde el botón **Servidor** del login sin recompilar.

## Base de datos

SQLite, archivo `smartvolt.db`. En Docker queda en el volumen `/data`. Las tablas son:

- `faenas`
- `asistencias`
- `solicitudes_horas_extra`
- `usuarios`

El backend crea las tablas al arrancar y siembra la faena por defecto y el administrador
inicial si no existen. No se cargan marcas ni solicitudes de ejemplo.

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

- 274 pruebas unitarias (JUnit 4, MockK, Robolectric y Compose UI Test).
- JaCoCo mide `viewmodel/`, `datos/`, `modelo/` y `util/`; excluye `ui/`, `MainActivity`,
  `AppNavHost`, `BuildConfig`, `R`, clases generadas por Room/KSP y `ReportePdf`.
- Resultado: **95,48 % de líneas** y **80,18 % de ramas**.
- Reporte HTML: `app/build/reports/jacoco/jacocoTestReport/html/index.html`.

## Firma de la entrega

`app/smartvolt-release.jks` y `keystore.properties` están versionados en el repositorio:

| Dato | Valor |
|---|---|
| Alias | `smartvolt` |
| Clave del almacén | `smartvolt123` |
| Clave del alias | `smartvolt123` |

El APK de entrega se copia a `C:\Users\juako\Desktop\SmartVolt-Asistencia.apk` y a
`entrega/SmartVolt-Asistencia.apk`.
