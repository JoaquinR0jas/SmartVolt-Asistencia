# Svolt

Aplicación Android de asistencia en terreno con geocerca, Bluetooth, horas extra y reporte mensual.

La app funciona sin backend. Los usuarios, la faena y las marcas viven en Room dentro del teléfono. El backend es opcional y solo se usa para sincronizar.

## Stack

- Android: Kotlin, Jetpack Compose, Material 3, Room, WorkManager, Retrofit, Gson.
- Backend: Spring Boot 3.5.7, Java 17, JdbcTemplate y SQLite.
- API externa: Open-Meteo para el clima de la faena.
- Pruebas: JUnit 4 en la app y Spring Boot Test en el backend.

## Modo offline

La app arranca y permite iniciar sesión sin conexión. La base local se siembra con:

| Rol | Correo | Clave |
|---|---|---|
| Administrador | joaq.rojasl@duocuc.cl | admin1234 |
| Capataz | capataz@smartvolt.cl | demo1234 |
| Obrero | obrero@smartvolt.cl | demo1234 |

También se crea la faena FAENA-DEMO-01 con nombre, dirección, centro y radio. No se cargan marcas de ejemplo.

Cada marca se guarda primero en Room con estado `PENDIENTE`. WorkManager intenta enviarla cuando hay red y el backend está configurado. Si no hay red, la marca permanece en el teléfono.

La administración de usuarios, el registro, la recuperación de clave y el perfil funcionan contra Room. El administrador puede crear, desactivar y restablecer la clave de un usuario local.

## Backend de sincronización

El backend no tiene login ni tokens. Sus rutas son:

```text
GET  /api/health
GET  /api/faenas/{siteId}
GET  /api/usuarios
POST /api/sync/usuarios
GET  /api/asistencias
POST /api/sync/marcas
GET  /api/solicitudes
POST /api/sync/solicitudes
PUT  /api/sync/faena
```

Los lotes de usuarios, marcas y solicitudes son idempotentes. El backend guarda en SQLite y
responde `{"recibidas": N}`. La app envia primero los usuarios saneados y despues las marcas
y solicitudes. Las claves, los hashes y los PIN nunca salen del telefono: el backend solo
guarda id, nombre, correo, rol, faena, capataz, estado activo y fecha de creacion.

### Ver datos desde el navegador

Despues de desplegar en Render:

```text
https://smartvolt-api-joaquin.onrender.com/api/usuarios
https://smartvolt-api-joaquin.onrender.com/api/asistencias
https://smartvolt-api-joaquin.onrender.com/api/solicitudes
```

`/api/usuarios` aparece con los tres perfiles demo (`ADM-001`, `CAP-001`, `OBR-001`) aunque
la app todavia no haya sincronizado. Las marcas y solicitudes incluyen el nombre del
trabajador y la fecha legible en hora de Chile.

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

En el login abre `Servidor`. Para el teléfono por USB:

```powershell
adb reverse tcp:8080 tcp:8080
```

Y usa:

```text
http://127.0.0.1:8080/
```

Por Wi-Fi usa la IPv4 del PC:

```text
http://192.168.1.36:8080/
```

La URL es solo para sincronizar. El login sigue siendo local.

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

Tamaños de esta entrega:

- `Svolt-Asistencia.apk`: 13.841.443 bytes.
- `smartvolt-api.jar`: 40.853.027 bytes.

## Estructura

- `app/src/main/java/cl/smartvolt/asistencia/`: app Android.
- `app/src/main/java/cl/smartvolt/asistencia/datos/local/`: Room, entidades, DAOs, semilla y mapeos.
- `app/src/main/java/cl/smartvolt/asistencia/sync/`: WorkManager.
- `app/src/main/java/cl/smartvolt/asistencia/viewmodel/`: ViewModels.
- `app/src/main/java/cl/smartvolt/asistencia/ui/view/`: pantallas Compose.
- `backend/src/main/java/cl/smartvolt/api/`: backend Spring Boot.
- `entrega/`: APK, jar, scripts y documentos de ejecución.

## Pruebas

Actualmente hay 28 pruebas:

- 14 de app: geocerca, reporte, semilla local, login local, sincronización pendiente y DTO
  seguro de usuario.
- 14 de backend: salud, faena, lotes, idempotencia, usuarios POST/GET sin claves,
  asistencias y solicitudes con nombre y fecha, error 400 y faena 404.

```bat
gradlew.bat testDebugUnitTest
cd backend
gradlew.bat test
```

Las pruebas cubren reglas y API. El GPS, Bluetooth, cámara y la interfaz se prueban a mano en un dispositivo.

## Documentación

- `entrega/README-EJECUCION.md`: instalación en otro PC y otro teléfono.
- `entrega/README-EXAMEN.md`: resumen para la entrega.
- `docs/diseno-modo-offline.md`: diseño del modo local.
- `docs/plan-modo-offline.md`: plan de implementación.
- `docs/api-rest.md`: contrato del backend.

## Limitaciones

- No se probó en un teléfono físico en esta pasada.
- No se probó el contenedor Docker porque Docker no estaba instalado en el entorno.
- El despliegue en Render lo hace el usuario con **Manual Deploy**; esta pasada no despliega.
- La sincronización requiere una URL accesible desde el teléfono.
- La app usa una base Room destructiva al cambiar de esquema; en esta versión se pierden datos locales anteriores.
- Las cuentas y la faena se siembran solo en una base nueva o cuando faltan.
- Las claves nunca salen del teléfono; el backend solo guarda perfiles saneados.
