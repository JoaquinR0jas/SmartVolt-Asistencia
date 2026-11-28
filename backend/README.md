# SmartVolt API

Microservicio REST en Java 17 con Spring Boot 3.5.7, JdbcTemplate y SQLite. Guarda las
faenas, las marcas de asistencia y las solicitudes de horas extra que antes vivian en Room.
El login y el calculo del reporte siguen en la app Android.

El contrato de endpoints y JSON esta en [`../docs/api-rest.md`](../docs/api-rest.md).

## Requisitos

- JDK 17. En este equipo: `C:\Users\juako\.jdks\jdk-17.0.20.1+1`.
- Gradle no hace falta instalarlo: el proyecto trae el wrapper 8.14.3.
- Docker y Docker Compose solo para levantar el contenedor.

## Estructura

```
backend/
  src/main/java/cl/smartvolt/api/
    controlador/   endpoints REST
    servicio/      reglas de negocio y datos demo
    repositorio/   SQL con JdbcTemplate
    modelo/        records de entrada y salida
    config/        DataSource SQLite y creacion de tablas
    error/         JSON {"error": "..."} y codigos HTTP
  src/test/java/cl/smartvolt/api/ApiTest.java
  Dockerfile
```

No se usa JPA ni Hibernate. `JdbcTemplate` ejecuta el SQL directamente sobre SQLite.

## Base de datos

La ruta sale de la variable `DB_PATH`:

| Entorno | Ruta |
|---|---|
| Local | `./data/smartvolt.db` (por defecto) |
| Docker / Render / Railway | `/data/smartvolt.db` |

Al arrancar se crean las tablas `faenas`, `asistencias` y `solicitudes_horas_extra` si no
existen. Tambien se siembra la faena `FAENA-DEMO-01` cuando falta.

Si `SEED_DEMO=true`, se cargan 7 asistencias y 3 solicitudes de noviembre de 2026. La misma
carga se puede pedir en caliente con `POST /api/demo/seed`, que borra las marcas y solicitudes
actuales antes de insertar las de ejemplo.

## Ejecutar en local

PowerShell, desde `backend/`:

```powershell
$env:JAVA_HOME = "C:\Users\juako\.jdks\jdk-17.0.20.1+1"
$env:DB_PATH = "./data/smartvolt.db"
$env:SEED_DEMO = "false"

.\gradlew.bat test
.\gradlew.bat bootRun
```

El servicio queda en `http://localhost:8080`.

Tambien se puede generar el jar y ejecutarlo:

```powershell
.\gradlew.bat bootJar
java -jar build\libs\smartvolt-api.jar
```

Para cargar los datos de ejemplo al arrancar:

```powershell
$env:SEED_DEMO = "true"
.\gradlew.bat bootRun
```

## Variables de entorno

| Variable | Por defecto | Uso |
|---|---|---|
| `DB_PATH` | `./data/smartvolt.db` | Archivo SQLite. En Docker: `/data/smartvolt.db`. |
| `PORT` | `8080` | Puerto HTTP. Render y Railway lo asignan solos. |
| `SEED_DEMO` | `false` | Carga los datos de noviembre de 2026 al arrancar. |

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
| GET | `/api/faenas/{siteId}` | Faena o 404 |
| PUT | `/api/faenas/{siteId}` | Crea o reemplaza la faena |
| GET | `/api/asistencias?siteId=&workerId=` | Marcas, mas recientes primero |
| POST | `/api/asistencias` | Crea una marca; id repetido da 409 |
| GET | `/api/solicitudes?siteId=&workerId=` | Solicitudes, mas recientes primero |
| POST | `/api/solicitudes` | Crea una solicitud |
| PATCH | `/api/solicitudes/{approvalId}` | Aprueba, rechaza o cancela |
| POST | `/api/demo/seed` | Recarga los datos de ejemplo |

Los filtros `siteId` y `workerId` son opcionales y se pueden combinar.

### Ejemplos curl

```bash
curl http://localhost:8080/api/health

curl http://localhost:8080/api/faenas/FAENA-DEMO-01

curl -X PUT http://localhost:8080/api/faenas/FAENA-DEMO-01 \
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

curl -X POST http://localhost:8080/api/demo/seed
```

En PowerShell se puede usar `curl.exe` con los mismos argumentos. Si se usa el alias
`curl` de PowerShell, hay que escribir el cuerpo en una variable y pasarlo con `-Body`.

### Errores

Todos los errores devuelven `{"error": "mensaje"}`:

| Codigo | Caso |
|---|---|
| 400 | Datos faltantes, formato invalido o estado no permitido |
| 404 | Faena o solicitud inexistente |
| 409 | `id` de asistencia o `approvalId` repetido |
| 500 | Fallo interno |

## Pruebas

```powershell
$env:JAVA_HOME = "C:\Users\juako\.jdks\jdk-17.0.20.1+1"
.\gradlew.bat test
```

`ApiTest` usa `@SpringBootTest` y `MockMvc` con un archivo SQLite temporal creado con
`Files.createTempFile`. Cubre salud, faena GET/PUT, asistencia POST/GET con filtros y orden,
solicitud POST/PATCH, seed, duplicados 409 y recursos inexistentes 404.

## Despliegue

### Render

El archivo `render.yaml` de la raiz define un Web Service Docker con disco persistente de
1 GB montado en `/data`. Pasos:

1. Subir el repositorio a GitHub.
2. En Render, elegir **New > Blueprint** y apuntar al repositorio.
3. Render lee `render.yaml`, construye `backend/Dockerfile` y monta el disco.
4. Verificar `https://NOMBRE.onrender.com/api/health`.

El disco persistente requiere un plan pagado (Starter o superior). En el plan gratuito el
servicio se suspende y no ofrece disco, asi que la base se perderia en cada despliegue.

### Railway

1. Crear un proyecto en Railway y conectar el repositorio.
2. Railway detecta `railway.json` y construye `backend/Dockerfile`.
3. Agregar un volumen montado en `/data`.
4. Definir `DB_PATH=/data/smartvolt.db` (y `SEED_DEMO=false`).
5. Generar el dominio publico y probar `/api/health`.

### Vercel

Vercel no sirve para este backend: no ejecuta un contenedor Java persistente y no ofrece un
volumen para el archivo SQLite. Para produccion usar Render o Railway. Para pruebas locales,
el telefono puede apuntar a la IP del PC en la misma red, por ejemplo
`http://192.168.1.10:8080/`.
