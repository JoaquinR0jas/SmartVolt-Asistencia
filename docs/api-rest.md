# API REST de SmartVolt

Microservicio en Java con Spring Boot y SQLite. Se levanta con Docker Compose y expone
la API en el puerto 8080. La app Android consume esta API con Retrofit. El login sigue
siendo local y el cálculo del reporte se hace en el teléfono.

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

### Datos de demostración

`POST /api/demo/seed`

Borra las asistencias y solicitudes actuales y carga datos de ejemplo para noviembre
de 2026. Sirve para probar el registro del mes sin tener que marcar con GPS y baliza.

```json
{ "asistencias": 7, "solicitudes": 3 }
```

## Errores

Los errores devuelven un JSON simple:

```json
{ "error": "La faena no existe" }
```

Códigos usados: 400 para datos inválidos, 404 para recurso inexistente, 409 para
duplicados y 500 para fallos internos.

## Base de datos

SQLite, archivo `smartvolt.db`. En Docker queda en el volumen `/data`. Las tablas son:

- `faenas`
- `asistencias`
- `solicitudes_horas_extra`

El backend crea las tablas al arrancar y siembra la faena por defecto si no existe.
Con `SEED_DEMO=true` también carga las marcas y solicitudes de ejemplo.
