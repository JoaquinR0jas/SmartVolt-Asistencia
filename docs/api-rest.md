# API REST de SmartVolt

Microservicio en Java con Spring Boot y SQLite. Se levanta con Docker Compose y expone
la API en el puerto 8080. La app Android consume esta API con Retrofit. El backend valida
el login y administra usuarios y cuadrillas; el cálculo del reporte se hace en el teléfono.

## Direcciones

| Uso | URL base |
|---|---|
| Backend en el PC | `http://localhost:8080/` |
| Emulador Android | `http://10.0.2.2:8080/` |
| Teléfono en la misma red | `http://IP_DEL_PC:8080/` |
| Producción | La URL que entrega Render o Railway |

## Endpoints

### Salud

`GET /api/health`

```json
{ "status": "ok" }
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

`POST /api/auth/logout` con `Authorization: Bearer <token>` invalida el token y responde 204.

`GET /api/auth/me` con `Authorization: Bearer <token>` devuelve el usuario de la sesión.

Los tokens son UUID y viven en memoria: al reiniciar el backend hay que volver a iniciar sesión.

### Usuarios y cuadrillas

Todas las rutas de usuarios exigen `Authorization: Bearer <token>`. Sin token o con un token
vencido responden 401; si el rol no corresponde, 403.

`GET /api/usuarios?rol=&capatazId=` (solo ADMIN)

Lista los usuarios. Los filtros `rol` (`ADMIN`, `CAPATAZ`, `OBRERO`) y `capatazId` son
opcionales y se pueden combinar.

`GET /api/usuarios/cuadrilla/{capatazId}` (ADMIN o ese mismo CAPATAZ)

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

Solo permite crear `OBRERO` o `CAPATAZ`. Para un CAPATAZ, `capatazId` debe ser `null`; para un
OBRERO es obligatorio y debe apuntar a un CAPATAZ existente. Responde 201 con el usuario creado,
sin clave ni hash.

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

SQLite, archivo `smartvolt.db`. En Docker queda en el volumen `/data`. Las tablas son:

- `faenas`
- `asistencias`
- `solicitudes_horas_extra`
- `usuarios`

El backend crea las tablas al arrancar y siembra la faena por defecto y el administrador
inicial si no existen. No se cargan marcas ni solicitudes de ejemplo.
