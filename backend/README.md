# Svolt API

Microservicio REST en Java 17 con Spring Boot 3.5.7, JdbcTemplate y SQLite. Es el backend
de sincronizacion de la app Android Svolt y ya esta publicado en Render.

La app es la fuente de verdad: el login, las cuentas, las claves y la administracion viven en
Room, dentro del telefono. El backend no autentica usuarios ni recibe tokens. Recibe lotes de
usuarios saneados, marcas, solicitudes e intentos, y entrega la faena.

> **Las claves nunca llegan al backend.** La tabla `usuarios` solo tiene id, nombre, correo,
> rol, faenaId, capatazId, activo y creadoMillis. No hay columnas para clave, hash ni PIN. Si
> un cliente envia `clave`, `claveHash` o `pin`, esos campos se ignoran.

El contrato completo esta en [`../docs/api-rest.md`](../docs/api-rest.md).

## Endpoints

Son 11 rutas:

| Metodo | Ruta | Uso |
|---|---|---|
| GET | `/api/health` | `{"status":"ok"}` |
| GET | `/api/faenas/{siteId}` | Faena o 404 |
| GET | `/api/usuarios` | Lista ordenada de perfiles saneados |
| GET | `/api/asistencias?siteId=&workerId=` | Marcas con nombre y fecha legible |
| GET | `/api/solicitudes?siteId=&workerId=` | Solicitudes con nombre y fechas legibles |
| GET | `/api/intentos?siteId=&workerId=` | Intentos fallidos con nombre, fecha, motivo y estado |
| POST | `/api/sync/usuarios` | Upsert idempotente de perfiles saneados |
| POST | `/api/sync/marcas` | Lote idempotente de marcas |
| POST | `/api/sync/solicitudes` | Lote idempotente de solicitudes |
| POST | `/api/sync/intentos` | Lote idempotente de intentos fallidos |
| PUT | `/api/sync/faena` | Guarda la faena completa |

Los endpoints de lectura no exponen claves. Las marcas, solicitudes e intentos resuelven el
nombre del trabajador con `LEFT JOIN usuarios`; si el perfil aun no se sincronizo, usan el
`workerId`. Los filtros `siteId` y `workerId` son opcionales y se pueden combinar.

## Estructura de paquetes

Cada capa tiene una subcarpeta por modulo. Asi no quedan todos los controladores, servicios
y repositorios de dominios distintos en la misma carpeta.

```text
backend/src/main/java/cl/smartvolt/api/
├── config/                 base de datos, OpenAPI y peticiones
├── controlador/
│   ├── salud/
│   ├── faena/
│   ├── sincronizacion/
│   ├── consulta/
│   └── usuario/
├── dto/
│   ├── asistencia/
│   ├── faena/
│   ├── comun/
│   ├── intento/
│   ├── solicitud/
│   └── usuario/
├── modelo/
│   ├── asistencia/
│   ├── faena/
│   ├── intento/
│   ├── solicitud/
│   └── usuario/
├── repositorio/
│   ├── asistencia/
│   ├── faena/
│   ├── intento/
│   ├── solicitud/
│   ├── usuario/
│   └── vista/
├── servicio/
│   ├── faena/
│   ├── sincronizacion/
│   └── usuario/
└── error/                  errores comunes
```

## Datos de demostracion

Al arrancar, si faltan, se siembran:

- La faena `FAENA-DEMO-01`.
- Los perfiles `ADM-001` (Joaquin Rojas), `CAP-001` (Julian Silva) y `OBR-001` (Valentina
  Vargas), sin claves.

Asi `/api/usuarios` no aparece vacio antes de la primera sincronizacion de la app. La app
puede actualizar esos perfiles con `POST /api/sync/usuarios`; el backend no sobrescribe datos
existentes con la semilla.

## Render

El servicio esta publicado en:

```text
https://smartvolt-api-joaquin.onrender.com/
```

Comprobar:

```text
https://smartvolt-api-joaquin.onrender.com/api/health
https://smartvolt-api-joaquin.onrender.com/api/usuarios
https://smartvolt-api-joaquin.onrender.com/api/asistencias
https://smartvolt-api-joaquin.onrender.com/api/solicitudes
https://smartvolt-api-joaquin.onrender.com/api/intentos
```

Swagger:

```text
https://smartvolt-api-joaquin.onrender.com/swagger-ui/index.html
https://smartvolt-api-joaquin.onrender.com/v3/api-docs
```

Si Render esta dormido, la primera peticion tarda unos segundos. No hay login ni boton
Authorize porque el backend no pide token.

`render.yaml` define un Web Service Docker en el plan free, sin disco persistente. En el plan
free la base se reinicia con cada despliegue o suspension. Al arrancar se vuelven a crear la
faena demo y los tres perfiles seguros; los datos que haya enviado la app se recuperan en la
siguiente sincronizacion.

Docker queda solo como alternativa opcional de despliegue. Los archivos `Dockerfile` y
`docker-compose.yml` estan en el repositorio, pero no se usa un contenedor local en esta
entrega.

## Variables de entorno

| Variable | Por defecto | Uso |
|---|---|---|
| `SMARTVOLT_DB_PATH` | `/tmp/smartvolt.db` | Archivo SQLite. En Render free: `/tmp/smartvolt.db`. |
| `PORT` | `8080` | Puerto HTTP. Render lo asigna solo. |
| `FAENA_DEFAULT` | `FAENA-DEMO-01` | Faena sembrada al arrancar. |

## Pruebas

```powershell
$env:JAVA_HOME = "C:\Users\juako\.jdks\jdk-17.0.20.1+1"
.\gradlew.bat clean test bootJar --no-daemon
```

`ApiTest` usa `@SpringBootTest` y `MockMvc` con SQLite temporal. Son 30 pruebas: salud, faena,
perfiles demo sin claves, sincronizacion e idempotencia de usuarios, asistencias y solicitudes
con nombre y fecha, intentos, lotes de marcas, solicitudes e intentos, guardado de faena,
fechas de Chile, actualizacion de decisiones, validaciones, limites de las vistas, migracion
de la tabla de usuarios, error 400, 404 y 409, y faena sin retroceso de version.

## Codigo

El codigo de la auditoria esta en el commit `c44282a`. La reorganizacion de paquetes conserva la misma logica.
