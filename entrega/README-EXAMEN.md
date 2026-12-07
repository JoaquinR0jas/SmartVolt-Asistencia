# Svolt - Entrega EFT

## Integrantes

Joaquín Rojas, Julián Silva y Valentina Vargas.

## Descripción

Svolt es una aplicación Android para registrar asistencia en faenas. Permite marcar entrada y salida con GPS y Bluetooth, respetar una geocerca, pedir horas extra, revisar la cuadrilla y exportar el reporte mensual en CSV y PDF.

La aplicación funciona sin backend. Los usuarios, la faena, las marcas, los intentos fallidos y las solicitudes se guardan en Room dentro del teléfono. El backend Spring Boot es opcional y sirve para sincronizar.

## Roles

- Administrador: usuarios locales, faena, horas extra y reporte.
- Supervisor: revisa la faena y el reporte en modo lectura.
- Capataz: revisa su cuadrilla y las marcas.
- Obrero: registra asistencia y solicita horas extra.

## Cuentas locales

| Rol | Correo | Clave |
|---|---|---|
| Administrador | joaq.rojasl@duocuc.cl | admin1234 |
| Capataz | capataz@smartvolt.cl | demo1234 |
| Obrero | obrero@smartvolt.cl | demo1234 |

Estas cuentas se crean en Room al abrir la app. No dependen del backend. La faena inicial es FAENA-DEMO-01, Faena Andes, con radio de 300 metros.

El administrador puede crear otros usuarios desde la pantalla Usuarios. Esos usuarios también quedan en la base local y no aparecen en el servidor hasta que WorkManager sincroniza.

## Modo offline

- Room es la fuente principal.
- El login valida correo y clave contra Room.
- Las claves se guardan con PBKDF2 y sal aleatoria.
- La sesión se guarda en SharedPreferences y se revalida contra Room al abrir la app.
- Las marcas, los intentos y las solicitudes nacen con estado `PENDIENTE`.
- WorkManager envía los lotes cuando hay red y el backend está configurado.
- Si no hay backend o la sincronización falla, los datos quedan en el teléfono.

La migración 2 a 3 conserva los datos locales y solo agrega la tabla de intentos. Una base anterior a la versión 2 se recrea y vuelve a cargar la semilla.

## Backend

El backend ya no autentica usuarios. Solo sincroniza.

Rutas:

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

Los lotes son idempotentes. La base es SQLite y tiene una tabla `usuarios` solo con perfiles saneados: id, nombre, correo, rol, faena, capataz, activo y creadoMillis. No guarda claves, hashes ni PIN. Al arrancar se siembran los tres perfiles demo (`ADM-001`, `CAP-001`, `OBR-001`).

`/api/usuarios` devuelve cuatro o cinco perfiles después de que el teléfono sincroniza, incluido el usuario creado en la app. Agrega `fechaCreacion` y nunca devuelve claves. `/api/intentos` devuelve nombre, fecha de Chile, motivo y estado, sin claves.

Un usuario creado desde el teléfono no aparece en el servidor hasta que WorkManager sincroniza.

Vista desde el navegador:

```text
https://smartvolt-api-joaquin.onrender.com/api/usuarios
https://smartvolt-api-joaquin.onrender.com/api/asistencias
https://smartvolt-api-joaquin.onrender.com/api/solicitudes
https://smartvolt-api-joaquin.onrender.com/api/intentos
```

Swagger:

```text
http://localhost:8080/swagger-ui/index.html
```

Los `GET /api/health` cada 5 segundos son el healthcheck de Render o Docker, no la app.

## Cómo ejecutar

Sin backend:

1. Instala `Svolt-Asistencia.apk`.
2. Inicia sesión con una cuenta local.
3. Usa la app normalmente.

Con backend:

```bat
cd entrega
run-backend.bat
```

Comprueba `http://localhost:8080/api/health`.

Para conectar el teléfono por USB con backend local por HTTP, usa un APK debug:

```powershell
adb reverse tcp:8080 tcp:8080
gradlew.bat assembleDebug -PsmartvoltApiUrl=http://127.0.0.1:8080/
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

En la app abre `Servidor` y usa `http://127.0.0.1:8080/`.

Para conectar por Wi-Fi usa la IPv4 del PC, por ejemplo `http://192.168.1.36:8080/`, también con APK debug.

El APK release solo acepta HTTPS y apunta por defecto a `https://smartvolt-api-joaquin.onrender.com/`. No acepta `http://IP_DEL_PC:8080/`.

Con Docker:

```powershell
docker compose up --build -d
```

## Funcionalidades

- Login local con tres cuentas iniciales.
- Administración local de usuarios y claves.
- Registro, recuperación y perfil locales.
- Marcación con GPS y baliza Bluetooth.
- Geocerca con radio configurable.
- Detección de ubicación simulada.
- Horas extra con aprobación.
- Panel de capataz y administración.
- Historial de marcas.
- Reporte mensual con horas y montos de tiempo.
- Exportación CSV y PDF.
- Clima de la faena con Open-Meteo.
- Sincronización con WorkManager.
- Registro de intentos fallidos con motivo y fecha.

## Auditoría de la app

- La sesión se revalida contra Room al abrir la app.
- La migración 2 a 3 conserva las marcas y solicitudes pendientes.
- El respaldo automático excluye la base local `smartvolt_local.db` completa.
- Se declara `BLUETOOTH_CONNECT` para Android 12 y superior.
- El release usa `usesCleartextTraffic=false`.
- El CSV se llama `registro-svolt-AAAA-MM.csv`.
- Los intentos tienen debounce de 5 segundos para no duplicar el mismo motivo.
- El doble toque queda bloqueado al registrar marcas y al decidir solicitudes.
- Una solicitud ya decidida no se vuelve a aprobar ni rechazar desde la app.
- El PDF maneja el error de generación y el error al guardar.

## Auditoría del backend

- Las aprobaciones y los rechazos reenviados desde la app actualizan la solicitud.
- Una solicitud ya decidida no vuelve a `PENDIENTE` por un reenvío atrasado.
- Las fechas de Chile usan `America/Santiago`.
- `GET /api/usuarios` agrega `fechaCreacion`.
- `GET /api/intentos` agrega `workerNombre`.
- La versión de la faena no retrocede: un PUT con versión menor responde 409.
- Hay validaciones de cuerpos, coordenadas, estados, fechas y límites.
- Hay índices para los filtros de las vistas.
- Las escrituras usan transacciones y SQLite trabaja con WAL.

## Pruebas

56 pruebas automatizadas:

- 26 de app: geocerca, reporte mensual y CSV, semilla local, login local, sesión revalidada contra Room, migración 2 a 3, sincronización pendiente, orden de envío, intentos, permisos Bluetooth, solicitudes ya decididas y DTO seguro de usuario.
- 30 de backend: salud, faena, perfiles demo sin claves, sincronización e idempotencia de usuarios, marcas, solicitudes, intentos, fechas de Chile, actualización de decisiones, validaciones, límites de las vistas, migración de la tabla de usuarios y faena sin retroceso de versión.

Comandos:

```bat
gradlew.bat testDebugUnitTest
cd backend
gradlew.bat test
```

No se declara un porcentaje de cobertura porque esta versión no tiene un reporte fresco. GPS, Bluetooth y la interfaz se prueban a mano en el dispositivo.

## Build

Con JDK 17:

```bat
gradlew.bat assembleRelease -PsmartvoltApiUrl=https://smartvolt-api-joaquin.onrender.com/
cd backend
gradlew.bat clean test bootJar
```

- APK final: `app\build\outputs\apk\release\app-release.apk` (13.841.439 bytes), firmado V2, certificado `CN=SmartVolt`.
- Jar final: `backend\build\libs\smartvolt-api.jar` (40.867.705 bytes).
- La copia en `entrega` puede variar en pocos bytes si no se reemplazó después de la última compilación.

## Archivos de la entrega

- `Svolt-Asistencia.apk`: aplicación firmada, release solo HTTPS.
- `smartvolt-api.jar`: backend de sincronización.
- `run-backend.bat`: arranque con Java.
- `keystore.properties` y `smartvolt-release.jks`: firma de demostración.
- `README-EJECUCION.md`: pasos para otro PC y teléfono.
- `Svolt-Guion-Exposicion.docx` y `.pdf`: guion de exposición.

## Limitaciones

- No se probó en teléfono físico en esta pasada.
- Docker no estaba instalado en el entorno; los archivos Docker están validados, pero el contenedor no se levantó aquí.
- Render se despliega con Manual Deploy. La instancia pública debe redesplegarse para publicar esta versión.
- La sincronización necesita que el teléfono alcance la URL del backend.
- No hay resolución de conflictos si dos dispositivos editan la misma faena al mismo tiempo.
- El backend no autentica usuarios ni valida la identidad del trabajador.
- La recuperación de clave es local; no envía correos.
- Las claves nunca salen del teléfono; el backend solo recibe perfiles saneados.
