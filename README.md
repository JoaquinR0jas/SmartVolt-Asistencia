# Svolt

Aplicación Android de asistencia en terreno con geocerca, Bluetooth, horas extra y reporte mensual.

La app funciona sin backend. Los usuarios, la faena, las marcas, los intentos fallidos y las solicitudes viven en Room dentro del teléfono. El backend Spring Boot es opcional y solo se usa para sincronizar.

## Stack

- Android: Kotlin, Jetpack Compose, Material 3, Room, WorkManager, Retrofit, Gson.
- Backend: Spring Boot 3.5.7, Java 17, JdbcTemplate y SQLite.
- API externa: Open-Meteo para el clima de la faena.
- Pruebas: JUnit 4 en la app y Spring Boot Test en el backend.

## Modo offline

La app arranca y permite iniciar sesión sin conexión. La base local se siembra con tres cuentas:

| Rol | Correo | Clave |
|---|---|---|
| Administrador | joaq.rojasl@duocuc.cl | admin1234 |
| Capataz | capataz@smartvolt.cl | demo1234 |
| Obrero | obrero@smartvolt.cl | demo1234 |

También se crea la faena FAENA-DEMO-01, Faena Andes, con dirección, centro y radio de 300 metros. No se cargan marcas de ejemplo.

Cada marca se guarda primero en Room con estado `PENDIENTE`. WorkManager intenta enviarla cuando hay red y el backend está configurado. Si no hay red, si el backend no responde o si la sincronización falla, la marca permanece en el teléfono.

La administración de usuarios, el registro, la recuperación de clave y el perfil funcionan contra Room. El administrador puede crear, desactivar y restablecer la clave de un usuario local. La sesión guardada se revalida contra Room al abrir la app: si la cuenta fue desactivada o eliminada, la sesión se cierra.

## Backend de sincronización

El backend no tiene login ni tokens. Sus rutas son:

```text
GET  /api/health
GET  /api/faenas/{siteId}
GET  /api/usuarios
GET  /api/asistencias
GET  /api/solicitudes
GET  /api/intentos
POST /api/sync/usuarios
POST /api/sync/marcas
POST /api/sync/solicitudes
POST /api/sync/intentos
PUT  /api/sync/faena
```

Los lotes de usuarios, marcas, intentos y solicitudes son idempotentes por identificador. El backend guarda en SQLite y responde `{"recibidas": N}`. La app envía primero los usuarios saneados, después las marcas, los intentos y las solicitudes, y al final la faena.

Los intentos fallidos se guardan cuando la marca no se puede concretar por geocerca, GPS, baliza, permisos, duplicado, secuencia de entrada y salida o error al guardar en el teléfono. Cada intento conserva el motivo, la fecha y los datos de ubicación disponibles; no contiene claves.

Las claves, los hashes y los PIN nunca salen del teléfono. El backend solo guarda id, nombre, correo, rol, faena, capataz, estado activo, fecha de creación y una fecha legible.

Un usuario creado desde el teléfono no aparece en el servidor hasta que WorkManager sincroniza. Por eso `/api/usuarios` puede mostrar tres perfiles demo al inicio y cuatro o cinco después de la primera sincronización, incluido el usuario creado en el teléfono.

### Ver datos desde el navegador

Después de desplegar en Render:

```text
https://smartvolt-api-joaquin.onrender.com/api/usuarios
https://smartvolt-api-joaquin.onrender.com/api/asistencias
https://smartvolt-api-joaquin.onrender.com/api/solicitudes
https://smartvolt-api-joaquin.onrender.com/api/intentos
```

`/api/usuarios` aparece con los tres perfiles demo (`ADM-001`, `CAP-001`, `OBR-001`) aunque la app todavía no haya sincronizado. Las marcas, las solicitudes y los intentos incluyen el nombre del trabajador y la fecha legible en hora de Chile. `/api/intentos` devuelve nombre, fecha de Chile, motivo y estado, sin claves.

Si en los registros del servidor aparece un `GET /api/health` cada 5 segundos, es el healthcheck de Render o de Docker, no la app. La app no consulta la salud en un bucle.

Swagger:

```text
http://localhost:8080/swagger-ui/index.html
```

## Ejecutar

### Solo la app

Instala `Svolt-Asistencia.apk` y entra con una de las tres cuentas. No necesitas backend.

### Backend con Java

```bat
cd entrega
run-backend.bat
```

Comprueba:

```text
http://localhost:8080/api/health
```

### Backend con Docker

```powershell
docker compose up --build -d
```

Si el puerto 8080 ya está ocupado, elige otro sin tocar el contenedor:

```powershell
$env:SMARTVOLT_API_PORT="8081"
docker compose up --build -d
```

Los archivos `backend/Dockerfile`, `docker-compose.yml` y `render.yaml` están incluidos. La alternativa sin Docker es `run-backend.bat`.

### Conectar la app con el backend

El APK release apunta por defecto a `https://smartvolt-api-joaquin.onrender.com/` y solo acepta HTTPS. No permite `http://IP_DEL_PC:8080/`.

Para usar un backend local por HTTP se compila un APK debug. Con el teléfono por USB:

```powershell
adb reverse tcp:8080 tcp:8080
gradlew.bat assembleDebug -PsmartvoltApiUrl=http://127.0.0.1:8080/
```

En el login abre `Servidor` y usa:

```text
http://127.0.0.1:8080/
```

Por Wi-Fi usa la IPv4 del PC y el mismo build debug:

```text
http://192.168.1.36:8080/
```

La URL es solo para sincronizar. El login sigue siendo local. Si el release rechaza una URL HTTP, no es un error: el manifiesto release tiene `usesCleartextTraffic=false`.

## Compilar

Con JDK 17:

```bat
gradlew.bat testDebugUnitTest assembleDebug
gradlew.bat assembleRelease -PsmartvoltApiUrl=https://smartvolt-api-joaquin.onrender.com/
```

Backend:

```bat
cd backend
gradlew.bat clean test bootJar
```

El APK release queda en `app\build\outputs\apk\release\app-release.apk` y el jar en `backend\build\libs\smartvolt-api.jar`.

Artefactos finales de esta entrega:

- APK release: 13.841.439 bytes, firmado con esquema V2, certificado `CN=SmartVolt`.
- Jar: 40.867.705 bytes.
- El APK release solo acepta HTTPS y apunta a Render por defecto.

Las copias incluidas en `entrega/` pueden variar en pocos bytes si no se reemplazaron después de la última compilación.

## Pruebas

Hay 56 pruebas automatizadas:

- 26 de app: geocerca, reporte mensual y CSV, semilla local, login local, sesión revalidada contra Room, migración 2 a 3, sincronización pendiente, orden de envío, intentos, permisos Bluetooth, solicitudes ya decididas y DTO seguro de usuario.
- 30 de backend: salud, faena, perfiles demo sin claves, sincronización e idempotencia de usuarios, marcas, solicitudes, intentos, fechas de Chile, actualización de decisiones, validaciones, límites de las vistas, migración de la tabla de usuarios y faena sin retroceso de versión.

```bat
gradlew.bat testDebugUnitTest
cd backend
gradlew.bat test
```

Las pruebas cubren reglas y API. GPS, Bluetooth, cámara y la interfaz se prueban a mano en un dispositivo. No se declara un porcentaje de cobertura porque esta versión no tiene un reporte fresco.

## Controles de esta versión

App:

- La sesión se revalida contra Room.
- La migración 2 a 3 conserva los datos locales.
- El respaldo automático excluye la base local completa.
- Se declara `BLUETOOTH_CONNECT` para Android 12 y superior.
- El release usa `usesCleartextTraffic=false`.
- El CSV se llama `registro-svolt-AAAA-MM.csv`.
- Los intentos tienen debounce de 5 segundos para no duplicar el mismo motivo.
- El doble toque queda bloqueado al registrar marcas y al decidir solicitudes.
- Una solicitud ya decidida no se vuelve a aprobar ni rechazar desde la app.
- El PDF maneja el error de generación y el error al guardar.

Backend:

- Las aprobaciones y los rechazos reenviados desde la app actualizan la solicitud.
- Las fechas de Chile usan `America/Santiago`.
- `/api/usuarios` agrega `fechaCreacion`.
- `/api/intentos` agrega `workerNombre`.
- La versión de la faena no retrocede: un PUT con versión menor responde 409.
- Hay validaciones de cuerpos, coordenadas, estados, fechas y límites.
- Hay índices para los filtros de las vistas.
- Las escrituras usan transacciones y SQLite trabaja con WAL.

## Estructura

- `app/src/main/java/cl/smartvolt/asistencia/`: app Android.
- `app/src/main/java/cl/smartvolt/asistencia/datos/local/`: Room, entidades, DAOs, semilla y mapeos.
- `app/src/main/java/cl/smartvolt/asistencia/sync/`: WorkManager.
- `app/src/main/java/cl/smartvolt/asistencia/viewmodel/`: ViewModels.
- `app/src/main/java/cl/smartvolt/asistencia/ui/view/`: pantallas Compose.
- `backend/src/main/java/cl/smartvolt/api/`: backend Spring Boot.
- `entrega/`: APK, jar, scripts y documentos de ejecución.

## Documentación

- `entrega/README-EJECUCION.md`: instalación en otro PC y otro teléfono.
- `entrega/README-EXAMEN.md`: resumen para la entrega.
- `docs/diseno-modo-offline.md`: diseño del modo local.
- `docs/plan-modo-offline.md`: plan de implementación.
- `docs/api-rest.md`: contrato del backend.
- `docs/guion-exposicion.md`: guion de la exposición.

## Limitaciones

- No se probó en un teléfono físico en esta pasada.
- No se probó el contenedor Docker porque Docker no estaba instalado en el entorno.
- El despliegue en Render se hace con Manual Deploy. La instancia pública debe redesplegarse para publicar esta versión.
- La sincronización requiere una URL accesible desde el teléfono.
- La migración 2 a 3 conserva los datos. Una base anterior a la versión 2 se recrea y vuelve a cargar la semilla.
- No hay resolución de conflictos si dos dispositivos editan la misma faena al mismo tiempo.
- El backend no autentica usuarios ni valida la identidad del trabajador.
- La recuperación de clave es local y no envía correos.
- Las claves y sus hashes nunca salen del teléfono; el backend solo guarda perfiles saneados.
