# API de sincronización Svolt

El backend está publicado en Render y es opcional para usar la app. La app funciona sin él y guarda todo en Room.

La app Android sigue siendo la fuente de verdad: el login, las cuentas y las claves viven solo en el teléfono. El backend recibe y muestra perfiles saneados para que la lista se pueda revisar en el navegador y para resolver el nombre del trabajador en las marcas, las solicitudes y los intentos.

Las claves nunca salen del teléfono. En Room se guarda un hash PBKDF2 con sal. El backend no tiene columnas `clave`, `claveHash` ni `pin`, y aunque un cliente intente enviarlas en el JSON, se ignoran. No hay login remoto ni token.

Este documento describe el contrato del código de `main` en el commit `c44282a`. El commit de documentación todavía no existe. La instancia de Render ya está publicada.

## URLs públicas

El backend ya está desplegado en Render:

```text
https://smartvolt-api-joaquin.onrender.com/api/health
https://smartvolt-api-joaquin.onrender.com/api/usuarios
https://smartvolt-api-joaquin.onrender.com/api/asistencias
https://smartvolt-api-joaquin.onrender.com/api/solicitudes
https://smartvolt-api-joaquin.onrender.com/api/intentos
https://smartvolt-api-joaquin.onrender.com/swagger-ui/index.html
```

Si Render está dormido, la primera petición tarda unos segundos en responder.

## Rutas

| Método | Ruta | Uso |
|---|---|---|
| GET | `/api/health` | Comprueba que el servicio está arriba |
| GET | `/api/faenas/{siteId}` | Devuelve la faena o 404 |
| GET | `/api/usuarios` | Lista de perfiles saneados, ordenada por rol, nombre e id |
| GET | `/api/asistencias` | Marcas con nombre y fecha legible |
| GET | `/api/solicitudes` | Solicitudes con nombre y fechas legibles |
| GET | `/api/intentos` | Intentos fallidos con nombre, fecha, motivo y estado |
| POST | `/api/sync/usuarios` | Recibe perfiles saneados y hace upsert idempotente |
| POST | `/api/sync/marcas` | Recibe un lote de marcas |
| POST | `/api/sync/solicitudes` | Recibe un lote de solicitudes y actualiza decisiones |
| POST | `/api/sync/intentos` | Recibe un lote de intentos fallidos |
| PUT | `/api/sync/faena` | Guarda la faena completa |

Los filtros `siteId` y `workerId` son opcionales y se pueden combinar en las vistas de asistencias, solicitudes e intentos.

Las vistas aceptan `limit` entre 1 y 1000. Si se omite, el valor por defecto es 500. Un `limit` fuera de rango responde 400.

Si en los registros aparece un `GET /api/health` cada 5 segundos, es el healthcheck de Render. No es la app.

## GET /api/health

Respuesta fija:

```json
{"status":"ok"}
```

No consulta la base ni valida usuarios. Sirve para el healthcheck de Render.

## GET /api/faenas/{siteId}

Devuelve la faena guardada. Si el `siteId` no existe, responde 404.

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

## GET /api/usuarios

Devuelve la lista completa ordenada por rol, nombre e id. No incluye claves, hashes ni PIN. Agrega `fechaCreacion` en hora de Chile y mantiene `creadoMillis`.

Al arrancar, el backend siembra tres perfiles demo seguros (`ADM-001`, `CAP-001`, `OBR-001`) para que la lista no aparezca vacía antes de la primera sincronización de la app. Si el administrador creó uno o dos usuarios desde el teléfono, después de sincronizar la lista muestra cuatro o cinco perfiles, incluido el usuario creado allí.

Un usuario creado desde el teléfono no aparece en el servidor hasta que WorkManager sincroniza. Si la base del backend se reinicia y la app todavía no sincronizó, vuelven a aparecer solo los tres perfiles demo.

Ejemplo con cuatro perfiles:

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
    "creadoMillis": 1796609304352,
    "fechaCreacion": "2026-12-06 23:28"
  },
  {
    "id": "CAP-001",
    "nombre": "Julian Silva",
    "correo": "capataz@smartvolt.cl",
    "rol": "CAPATAZ",
    "faenaId": "FAENA-DEMO-01",
    "capatazId": null,
    "activo": true,
    "creadoMillis": 1796609304352,
    "fechaCreacion": "2026-12-06 23:28"
  },
  {
    "id": "OBR-001",
    "nombre": "Valentina Vargas",
    "correo": "obrero@smartvolt.cl",
    "rol": "OBRERO",
    "faenaId": "FAENA-DEMO-01",
    "capatazId": "CAP-001",
    "activo": true,
    "creadoMillis": 1796609304352,
    "fechaCreacion": "2026-12-06 23:28"
  },
  {
    "id": "OBR-002",
    "nombre": "Ana Perez",
    "correo": "ana.perez@smartvolt.cl",
    "rol": "OBRERO",
    "faenaId": "FAENA-DEMO-01",
    "capatazId": "CAP-001",
    "activo": true,
    "creadoMillis": 1796609950239,
    "fechaCreacion": "2026-12-06 23:39"
  }
]
```

## POST /api/sync/usuarios

Recibe una lista de perfiles saneados. Es idempotente por `id`: reenviar el mismo lote no duplica filas y actualiza los datos visibles si cambiaron.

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
    "creadoMillis": 1796609950239
  }
]
```

Respuesta:

```json
{"recibidas": 1}
```

`rol` acepta `ADMIN`, `CAPATAZ` u `OBRERO`. El correo debe tener formato válido y no se aceptan ids repetidos dentro del mismo lote. Si el cuerpo incluye `clave`, `claveHash` o `pin`, esos campos no se guardan ni se devuelven. Si `creadoMillis` llega en 0, el backend usa la hora actual.

## GET /api/asistencias

Devuelve las marcas más recientes primero. Agrega `workerNombre` (resuelto con la tabla `usuarios`, o el `workerId` si aún no se sincronizó) y `fecha` en hora de Chile. Los millis originales siguen disponibles.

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
    "syncState": "SINCRONIZADA"
  }
]
```

## POST /api/sync/marcas

Recibe una lista de asistencias. Es idempotente por `id`: si la fila ya existe, se ignora.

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
    "syncState": "SINCRONIZADA"
  }
]
```

Respuesta:

```json
{"recibidas": 1}
```

Validaciones principales:

- `id`, `workerId`, `siteId`, `timestampMillis`, `type` y `syncState` son obligatorios.
- `type` acepta `CHECK_IN` o `CHECK_OUT`.
- `syncState` acepta `PENDIENTE` o `SINCRONIZADA`.
- `latitude` y `longitude` deben venir juntas y dentro de rango.
- `accuracyMeters` no puede ser negativo.
- Un lote vacío o con ids repetidos responde 400.
- `beaconId`, `rssi` y `mockSignal` son opcionales.

## GET /api/solicitudes

Devuelve las solicitudes más recientes primero. Agrega `workerNombre`, `approverNombre` y fechas legibles.

`fecha` corresponde al día calendario de `dateMillis` y se formatea en UTC para no mostrar el día anterior. `fechaInicio`, `fechaFin` y `fechaCreacion` se formatean en hora de Chile.

```json
[
  {
    "approvalId": "OT-001",
    "workerId": "OBR-001",
    "workerNombre": "Valentina Vargas",
    "siteId": "FAENA-DEMO-01",
    "dateMillis": 1793847600000,
    "fecha": "2026-11-05",
    "authorizedStartMillis": 1793912400000,
    "fechaInicio": "2026-11-05 18:00",
    "authorizedEndMillis": 1793919600000,
    "fechaFin": "2026-11-05 20:00",
    "approverRole": "ADMIN",
    "approverId": "ADM-001",
    "approverNombre": "Joaquin Rojas",
    "status": "APROBADA",
    "reason": "Apoyo en cierre de turno",
    "decisionNote": null,
    "createdAtMillis": 1793920200000,
    "fechaCreacion": "2026-11-05 20:30"
  }
]
```

## POST /api/sync/solicitudes

Recibe una lista de solicitudes. Es idempotente por `approvalId`.

```json
[
  {
    "approvalId": "OT-001",
    "workerId": "OBR-001",
    "siteId": "FAENA-DEMO-01",
    "dateMillis": 1793847600000,
    "authorizedStartMillis": 1793912400000,
    "authorizedEndMillis": 1793919600000,
    "approverRole": "ADMIN",
    "approverId": "ADM-001",
    "status": "APROBADA",
    "reason": "Apoyo en cierre de turno",
    "decisionNote": null,
    "createdAtMillis": 1793920200000
  }
]
```

Respuesta:

```json
{"recibidas": 1}
```

La app es la fuente de verdad y también reenvía las decisiones. Si la solicitud ya existe:

- Una fila `PENDIENTE` se puede actualizar con la decisión nueva.
- Una fila ya `APROBADA`, `RECHAZADA` o `CANCELADA` no vuelve a `PENDIENTE` por un reenvío atrasado.
- Una decisión nueva distinta de `PENDIENTE` se guarda.

Validaciones principales:

- `approvalId`, `workerId`, `siteId`, `approverRole`, `approverId` y `status` son obligatorios.
- `status` acepta `PENDIENTE`, `APROBADA`, `RECHAZADA` o `CANCELADA`.
- `dateMillis`, `authorizedStartMillis`, `authorizedEndMillis` y `createdAtMillis` deben ser mayores que cero.
- La hora de término debe ser mayor que la hora de inicio.
- Un lote vacío o con ids repetidos responde 400.

## GET /api/intentos

Devuelve los intentos fallidos más recientes primero. Agrega `workerNombre` y `fecha` en hora de Chile. No devuelve claves.

Los intentos se guardan cuando la app no puede concretar una marca por geocerca, GPS, baliza, permisos, duplicado, secuencia de entrada y salida o error al guardar en el teléfono.

```json
[
  {
    "id": "I-001",
    "workerId": "OBR-001",
    "workerNombre": "Valentina Vargas",
    "siteId": "FAENA-DEMO-01",
    "timestampMillis": 1793617500000,
    "fecha": "2026-11-02 08:05",
    "type": "CHECK_IN",
    "reason": "No puedes registrar: estás a 480 m del centro de Faena Andes. El radio permitido es de 300 m.",
    "latitude": -33.354,
    "longitude": -70.52,
    "accuracyMeters": 8.0,
    "beaconId": "BEACON-01",
    "syncState": "SINCRONIZADA"
  }
]
```

## POST /api/sync/intentos

Recibe una lista de intentos fallidos. Es idempotente por `id`: si el intento ya existe, se ignora.

```json
[
  {
    "id": "I-001",
    "workerId": "OBR-001",
    "siteId": "FAENA-DEMO-01",
    "timestampMillis": 1793617500000,
    "type": "CHECK_IN",
    "reason": "No puedes registrar: estás a 480 m del centro de Faena Andes. El radio permitido es de 300 m.",
    "latitude": -33.354,
    "longitude": -70.52,
    "accuracyMeters": 8.0,
    "beaconId": "BEACON-01",
    "syncState": "SINCRONIZADA"
  }
]
```

Respuesta:

```json
{"recibidas": 1}
```

Validaciones principales:

- `id`, `workerId`, `siteId`, `timestampMillis`, `type`, `reason` y `syncState` son obligatorios.
- `type` acepta `CHECK_IN` o `CHECK_OUT`.
- `syncState` acepta `PENDIENTE` o `SINCRONIZADA`.
- `latitude` y `longitude` deben venir juntas y dentro de rango.
- Un lote vacío o con ids repetidos responde 400.

## PUT /api/sync/faena

Recibe la faena completa y devuelve la faena guardada. Todos los campos son obligatorios.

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

Reglas:

- `siteId`, `name` y `address` no pueden estar vacíos.
- `latitude` debe estar entre -90 y 90.
- `longitude` debe estar entre -180 y 180.
- `radiusMeters` debe ser mayor que cero.
- `perimeterVersion` debe ser mayor que cero.
- `active` es obligatorio.
- Si la versión enviada es menor que la guardada, responde 409 y no pisa la faena.

## Sincronización desde la app

WorkManager ejecuta un único trabajo con nombre `smartvolt-sync`, exige red conectada y usa backoff exponencial de 30 segundos.

Orden de envío:

1. `POST /api/sync/usuarios` con todos los perfiles saneados.
2. `POST /api/sync/marcas` en lotes de 50.
3. `POST /api/sync/intentos` en lotes de 50.
4. `POST /api/sync/solicitudes` en lotes de 50.
5. `PUT /api/sync/faena` y luego `GET /api/faenas/{siteId}` para refrescar la copia local.

Si un lote falla, la sincronización se corta y los registros siguen con estado `PENDIENTE` en Room. WorkManager reintenta después. Si el servidor no está configurado, la app sigue en modo local y no envía nada.

Cada lote se procesa con un máximo de 20 vueltas de 50 registros por ejecución. Si quedan más pendientes, se completan en una ejecución posterior.

## Fechas

- Las marcas y los intentos usan `America/Santiago` para `fecha`.
- Las solicitudes usan UTC solo para el día calendario `fecha`, porque `dateMillis` representa una medianoche UTC.
- `fechaInicio`, `fechaFin` y `fechaCreacion` usan `America/Santiago`.
- `GET /api/usuarios` agrega `fechaCreacion` en `America/Santiago`.
- Los millis originales se mantienen en todas las vistas.

## Errores

Todos los errores usan la misma forma:

```json
{"error":"mensaje"}
```

- 400: datos inválidos, lote vacío, ids repetidos, coordenadas fuera de rango o `limit` inválido.
- 404: faena o ruta no encontrada.
- 405: método HTTP no permitido.
- 406: formato de respuesta no soportado.
- 409: versión de faena menor que la actual o choque de clave primaria.
- 415: tipo de contenido no soportado.
- 500: error interno.

## Datos que guarda el backend

Tablas SQLite:

- `faenas`
- `usuarios` (solo campos visibles del perfil; sin claves)
- `asistencias`
- `intentos_asistencia`
- `solicitudes_horas_extra`

Hay índices para `workerId`, `siteId` y las fechas usadas por las vistas. Las escrituras usan transacciones. SQLite trabaja con WAL y un tiempo de espera de 5 segundos para reducir bloqueos entre lectura y escritura.

La base local del backend se puede borrar sin afectar los datos del teléfono. En Render gratuito la base se reinicia con cada despliegue o suspensión; al arrancar se vuelven a crear la faena demo y los tres perfiles seguros. Los datos del teléfono se recuperan en la siguiente sincronización.

## Seguridad

Lo que hay:

- Claves locales con PBKDF2 y sal en Room.
- Sesión revalidada contra Room al abrir la app.
- Roles `ADMIN`, `CAPATAZ` y `OBRERO`.
- Backend sin columnas de clave, hash o PIN.
- SQL parametrizado.
- Validación de cuerpos y límites.
- APK release con `usesCleartextTraffic=false`, por lo que solo acepta HTTPS.
- Respaldo automático de Android excluido para la base local.

Lo que no hay:

- Login remoto, token o autenticación del backend.
- Validación de identidad del trabajador en el servidor.
- Firma de los lotes.
- Resolución de conflictos entre dispositivos.

Para producción habría que agregar autenticación de servicio o una clave de sincronización, firmar o cifrar los lotes y separar las credenciales de demostración.

## Swagger

```text
https://smartvolt-api-joaquin.onrender.com/swagger-ui/index.html
https://smartvolt-api-joaquin.onrender.com/v3/api-docs
```

No hay botón Authorize porque el backend no pide token.

## Ejecutar

El backend ya está publicado en Render. No se levanta un servidor propio para esta entrega: la app release apunta a `https://smartvolt-api-joaquin.onrender.com/` y sincroniza cuando hay red.

Si Render está dormido, la primera petición tarda. Se puede abrir `/api/health` o Swagger para despertarlo antes de la demo.

Docker queda solo como alternativa opcional de despliegue. El repositorio incluye `backend/Dockerfile`, `docker-compose.yml` y `render.yaml`, pero no se usa un contenedor local en esta entrega.
