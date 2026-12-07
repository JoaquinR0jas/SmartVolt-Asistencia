# Svolt - Entrega EFT

## Integrantes

Joaquín Rojas, Julián Silva y Valentina Vargas.

## Descripción

Svolt es una aplicación Android para registrar asistencia en faenas. Permite marcar entrada y salida con GPS y Bluetooth, respetar una geocerca, pedir horas extra, revisar la cuadrilla y exportar el reporte mensual en CSV y PDF.

La aplicación funciona sin backend. Los usuarios, la faena, las marcas y las solicitudes se guardan en Room dentro del teléfono. El backend Spring Boot es opcional y sirve para sincronizar.

## Roles

- Administrador: usuarios locales, faena, horas extra y reporte.
- Supervisor: revisa la faena y el reporte.
- Capataz: revisa su cuadrilla y las marcas.
- Obrero: registra asistencia y solicita horas extra.

## Cuentas locales

| Rol | Correo | Clave |
|---|---|---|
| Administrador | joaq.rojasl@duocuc.cl | admin1234 |
| Capataz | capataz@smartvolt.cl | demo1234 |
| Obrero | obrero@smartvolt.cl | demo1234 |

Estas cuentas se crean en Room al abrir la app. No dependen del backend. La faena inicial es FAENA-DEMO-01, Faena Andes, con radio de 300 metros.

El administrador puede crear otros usuarios desde la pantalla Usuarios. Esos usuarios también quedan en la base local.

## Modo offline

- Room es la fuente principal.
- El login valida correo y clave contra Room.
- Las claves se guardan con PBKDF2 y sal aleatoria.
- La sesión se conserva en SharedPreferences.
- Las marcas y solicitudes nacen con estado `PENDIENTE`.
- WorkManager envía los lotes cuando hay red y el backend está configurado.
- Si no hay backend, la app sigue funcionando y las marcas quedan pendientes.

## Backend

El backend ya no autentica usuarios. Solo sincroniza.

Rutas:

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

Los lotes son idempotentes. La base es SQLite y tiene una tabla `usuarios` solo con perfiles
saneados: id, nombre, correo, rol, faena, capataz, activo y creadoMillis. No guarda claves,
hashes ni PIN; esos datos se quedan en Room. Al arrancar se siembran los tres perfiles demo
(`ADM-001`, `CAP-001`, `OBR-001`).

Vista desde el navegador:

```text
https://smartvolt-api-joaquin.onrender.com/api/usuarios
https://smartvolt-api-joaquin.onrender.com/api/asistencias
https://smartvolt-api-joaquin.onrender.com/api/solicitudes
```

Swagger:

```text
http://localhost:8080/swagger-ui/index.html
```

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

Para conectar el teléfono por USB:

```powershell
adb reverse tcp:8080 tcp:8080
```

En la app abre `Servidor` y usa `http://127.0.0.1:8080/`.

Para conectar por Wi-Fi usa la IPv4 del PC, por ejemplo `http://192.168.1.36:8080/`.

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

## Pruebas

14 pruebas de app:

- Geocerca.
- Reporte mensual y CSV.
- Semilla local.
- Login local.
- Sincronización pendiente y orden usuarios → marcas.
- DTO seguro de usuario sin claveHash.

14 pruebas de backend:

- Salud.
- Faena.
- Perfiles demo en `/api/usuarios` sin claves.
- Sincronización e idempotencia de usuarios.
- Lote de marcas y asistencias JSON con nombre y fecha.
- Lote de solicitudes y solicitudes JSON con nombre y fecha.
- Guardado de faena.
- Error 400 y faena no encontrada.

Comandos:

```bat
gradlew.bat testDebugUnitTest
cd backend
gradlew.bat test
```

## Build

Con JDK 17:

```bat
gradlew.bat assembleRelease -PsmartvoltApiUrl=https://smartvolt-api-joaquin.onrender.com/
cd backend
gradlew.bat clean test bootJar
```

- APK: `app\build\outputs\apk\release\app-release.apk` (13.841.443 bytes).
- Jar: `backend\build\libs\smartvolt-api.jar` (40.851.875 bytes).

## Archivos de la entrega

- `Svolt-Asistencia.apk`: aplicación firmada.
- `smartvolt-api.jar`: backend de sincronización.
- `run-backend.bat`: arranque con Java.
- `README-EJECUCION.md`: pasos para otro PC y teléfono.
- `Svolt-Guion-Exposicion.docx` y `.pdf`: guion de exposición.

## Limitaciones

- No se probó en teléfono físico en esta pasada.
- Docker no estaba instalado en el entorno; los archivos Docker están validados, pero el contenedor no se levantó aquí.
- El despliegue en Render lo hace el usuario con **Manual Deploy**; esta pasada no despliega.
- La sincronización necesita que el teléfono alcance la URL del backend.
- La base Room usa migración destructiva en esta versión; al cambiar de esquema se pierden datos locales.
- La recuperación de clave es local; no envía correos.
- Las claves nunca salen del teléfono; el backend solo recibe perfiles saneados.
