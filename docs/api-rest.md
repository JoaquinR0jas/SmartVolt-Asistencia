# API de sincronizacion Svolt

El backend es opcional. La app funciona sin el y guarda todo en Room.

La app Android sigue siendo la fuente de verdad: el login, las cuentas y las claves viven
solo en el telefono. El backend recibe y muestra **perfiles saneados** para que la lista se
pueda revisar en el navegador y para resolver el nombre del trabajador en las marcas.

> **Las claves nunca salen del telefono.** En Room se guarda un hash PBKDF2 con sal. El
> backend no tiene columnas `clave`, `claveHash` ni `pin`, y aunque un cliente intente
> enviarlas en el JSON, se ignoran. No hay login remoto ni token.

## URLs publicas

Despues del despliegue en Render:

```text
https://smartvolt-api-joaquin.onrender.com/api/health
https://smartvolt-api-joaquin.onrender.com/api/usuarios
https://smartvolt-api-joaquin.onrender.com/api/asistencias
https://smartvolt-api-joaquin.onrender.com/api/solicitudes
https://smartvolt-api-joaquin.onrender.com/swagger-ui/index.html
```

En local cambia el dominio por `http://localhost:8080`.

## Rutas

| Metodo | Ruta | Uso |
|---|---|---|
| GET | `/api/health` | Comprueba que el servicio esta arriba |
| GET | `/api/faenas/{siteId}` | Devuelve la faena o 404 |
| GET | `/api/usuarios` | Lista completa de perfiles saneados, ordenada |
| POST | `/api/sync/usuarios` | Recibe perfiles saneados y hace upsert idempotente |
| GET | `/api/asistencias?siteId=&workerId=` | Marcas con nombre y fecha legible |
| POST | `/api/sync/marcas` | Recibe un lote de marcas |
| GET | `/api/solicitudes?siteId=&workerId=` | Solicitudes con nombre y fechas legibles |
| POST | `/api/sync/solicitudes` | Recibe un lote de solicitudes |
| PUT | `/api/sync/faena` | Guarda la faena completa |

Los filtros `siteId` y `workerId` son opcionales y se pueden combinar.

### GET /api/health

```json
{"status":"ok"}
```

### GET /api/faenas/{siteId}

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

### GET /api/usuarios

Devuelve la lista completa ordenada por rol, nombre e id. No incluye claves, hashes ni PIN.
Si la base se reinicio y la app aun no sincronizo, el backend siembra tres perfiles demo
seguros (`ADM-001`, `CAP-001`, `OBR-001`) para que la lista no aparezca vacia.

```json
[
  {
    "id": "ADM-001",
    "nombre": "Joaquin Rojas",
    "correo": "joaq.rojasl@duocuc.cl",
    "rol": "ADMIN",
    "faenaId": "FAENA-DEMO-01",
    "capatazId": null,
    "activo": true,
    "creadoMillis": 1796601950239
  },
  {
    "id": "CAP-001",
    "nombre": "Julian Silva",
    "correo": "capataz@smartvolt.cl",
    "rol": "CAPATAZ",
    "faenaId": "FAENA-DEMO-01",
    "capatazId": null,
    "activo": true,
    "creadoMillis": 1796601950239
  },
  {
    "id": "OBR-001",
    "nombre": "Valentina Vargas",
    "correo": "obrero@smartvolt.cl",
    "rol": "OBRERO",
    "faenaId": "FAENA-DEMO-01",
    "capatazId": "CAP-001",
    "activo": true,
    "creadoMillis": 1796601950239
  }
]
```

### POST /api/sync/usuarios

Recibe una lista de perfiles saneados. Es idempotente por `id`: reenviar el mismo lote no
duplica filas y actualiza los datos visibles si cambiaron.

```json
[
  {
    "id": "OBR-002",
    "nombre": "Ana Perez",
    "correo": "ana.perez@smartvolt.cl",
    "rol": "OBRERO",
    "faenaId": "FAENA-DEMO-01",
    "capatazId": "CAP-001",
    "activo": true,
    "creadoMillis": 1796601950239
  }
]
```

Respuesta:

```json
{"recibidas": 1}
```

`rol` acepta `ADMIN`, `SUPERVISOR`, `CAPATAZ` u `OBRERO`. Si el cuerpo incluye `clave`,
`claveHash` o `pin`, esos campos no se guardan ni se devuelven.

### GET /api/asistencias

Devuelve las marcas mas recientes primero. Agrega `workerNombre` (resuelto con la tabla
`usuarios`, o el `workerId` si aun no se sincronizo) y `fecha` en hora de Chile. Los millis
originales siguen disponibles.

```json
[
  {
    "id": "A-001",
    "workerId": "OBR-001",
    "workerNombre": "Valentina Vargas",
    "siteId": "FAENA-DEMO-01",
    "timestampMillis": 1793617200000,
    "fecha": "2026-11-02 08:00",
    "type": "CHECK_IN",
    "latitude": -33.35,
    "longitude": -70.52,
    "accuracyMeters": 5.0,
    "beaconId": "BEACON-01",
    "rssi": -60,
    "mockSignal": false,
    "syncState": "PENDIENTE"
  }
]
```

### POST /api/sync/marcas

Recibe una lista de asistencias. Es idempotente por `id`.

```json
[
  {
    "id": "A-001",
    "workerId": "OBR-001",
    "siteId": "FAENA-DEMO-01",
    "timestampMillis": 1793617200000,
    "type": "CHECK_IN",
    "latitude": -33.35,
    "longitude": -70.52,
    "accuracyMeters": 5.0,
    "beaconId": "BEACON-01",
    "rssi": -60,
    "mockSignal": false,
    "syncState": "PENDIENTE"
  }
]
```

Respuesta:

```json
{"recibidas": 1}
```

### GET /api/solicitudes

Devuelve las solicitudes mas recientes primero. Agrega `workerNombre`, `approverNombre` y
fechas legibles en hora de Chile.

```json
[
  {
    "approvalId": "OT-001",
    "workerId": "OBR-001",
    "workerNombre": "Valentina Vargas",
    "siteId": "FAENA-DEMO-01",
    "dateMillis": 1793847600000,
    "fecha": "2026-11-05 00:00",
    "authorizedStartMillis": 1793912400000,
    "fechaInicio": "2026-11-05 18:00",
    "authorizedEndMillis": 1793919600000,
    "fechaFin": "2026-11-05 20:00",
    "approverRole": "ADMIN",
    "approverId": "ADM-001",
    "approverNombre": "Joaquin Rojas",
    "status": "PENDIENTE",
    "reason": "Apoyo en cierre de turno",
    "decisionNote": null,
    "createdAtMillis": 1793920200000,
    "fechaCreacion": "2026-11-05 20:30"
  }
]
```

### POST /api/sync/solicitudes

Recibe una lista de solicitudes. Es idempotente por `approvalId`.

Respuesta:

```json
{"recibidas": 1}
```

### PUT /api/sync/faena

Recibe la faena completa y devuelve la faena guardada.

```json
{
  "siteId": "FAENA-DEMO-01",
  "name": "Faena Andes",
  "address": "Camino a Farellones km 12, Lo Barnechea",
  "latitude": -33.35,
  "longitude": -70.52,
  "radiusMeters": 300,
  "perimeterVersion": 2,
  "active": true
}
```

## Errores

Todos los errores usan la misma forma:

```json
{"error":"mensaje"}
```

- 400: datos invalidos (por ejemplo, usuario sin id, nombre o rol valido).
- 404: faena o ruta no encontrada.
- 409: choque de clave primaria en una insercion no idempotente.
- 500: error interno.

## Datos que guarda el backend

Tablas SQLite:

- `faenas`
- `usuarios` (solo campos visibles del perfil; sin claves)
- `asistencias`
- `solicitudes_horas_extra`

La base local del backend se puede borrar sin afectar los datos del telefono. En Render free
la base se reinicia con cada despliegue o suspension; al arrancar se vuelven a crear la faena
demo y los tres perfiles seguros.

## Swagger

```text
http://localhost:8080/swagger-ui/index.html
http://localhost:8080/v3/api-docs
```

En Render:

```text
https://smartvolt-api-joaquin.onrender.com/swagger-ui/index.html
```

## Ejecutar

```bat
cd entrega
run-backend.bat
```

Con Docker:

```powershell
docker compose up --build -d
```

La base local esta en `%TEMP%\smartvolt-sync.db` cuando se usa `run-backend.bat`.
