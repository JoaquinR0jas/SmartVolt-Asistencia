# API de sincronización SmartVolt

El backend es opcional. La app funciona sin él y guarda todo en Room.

El backend no tiene login, tokens ni tabla de usuarios. Solo recibe sincronización y entrega la faena.

## Rutas

### GET /api/health

Respuesta:

```json
{"status":"ok"}
```

### GET /api/faenas/{siteId}

Devuelve la faena o 404.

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

### POST /api/sync/marcas

Recibe una lista de asistencias. La operación es idempotente por `id`.

```json
[
  {
    "id": "A-001",
    "workerId": "OBR-001",
    "siteId": "FAENA-DEMO-01",
    "timestampMillis": 1793900000000,
    "type": "CHECK_IN",
    "latitude": -33.35,
    "longitude": -70.52,
    "accuracyMeters": 5.0,
    "beaconId": "baliza-1",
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

### POST /api/sync/solicitudes

Recibe una lista de solicitudes de horas extra. Es idempotente por `approvalId`.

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

- 400: datos inválidos.
- 404: faena no encontrada.
- 500: error interno.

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

La base local está en `%TEMP%\smartvolt-sync.db` cuando se usa `run-backend.bat`. En Docker se usa el volumen definido en `docker-compose.yml`.

## Datos

El backend guarda:

- `faenas`
- `asistencias`
- `solicitudes_horas_extra`

No guarda usuarios ni claves. La autenticación y los usuarios viven en Room, en el teléfono.
