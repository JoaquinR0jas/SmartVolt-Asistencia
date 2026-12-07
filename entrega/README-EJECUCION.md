# Cómo ejecutar Svolt

Svolt tiene dos formas de uso:

1. Solo la app. Funciona sin backend, con las cuentas, la faena y los datos guardados en el teléfono.
2. La app con backend. El backend es opcional y sirve para sincronizar usuarios, marcas, intentos, solicitudes y la faena.

## 1. Lo más rápido: solo la app

1. Instala `Svolt-Asistencia.apk` en el teléfono.
2. Abre la aplicación.
3. Inicia sesión con una de las cuentas locales:

| Rol | Correo | Clave |
|---|---|---|
| Administrador | joaq.rojasl@duocuc.cl | admin1234 |
| Capataz | capataz@smartvolt.cl | demo1234 |
| Obrero | obrero@smartvolt.cl | demo1234 |

No necesitas backend, Wi-Fi ni configurar una URL para entrar.

La app ya trae la faena FAENA-DEMO-01, los tres perfiles y el resto de las pantallas. No trae marcas de ejemplo.

Las marcas se guardan en Room dentro del teléfono y quedan con estado pendiente. Si después configuras el backend, WorkManager las envía cuando hay red. Si la sincronización falla, la marca, el intento o la solicitud siguen en el teléfono.

## 2. Backend opcional de sincronización

El backend no autentica usuarios. Solo recibe datos.

Requisitos:

- Java 17 o superior.
- El archivo `smartvolt-api.jar`.
- La ventana del backend debe quedar abierta mientras se sincroniza.

En Windows:

```bat
cd entrega
run-backend.bat
```

Comprueba en el PC:

```text
http://localhost:8080/api/health
```

Debe responder:

```json
{"status":"ok"}
```

Swagger queda en:

```text
http://localhost:8080/swagger-ui/index.html
```

Las listas para revisar desde el navegador son:

```text
http://localhost:8080/api/usuarios
http://localhost:8080/api/asistencias
http://localhost:8080/api/solicitudes
http://localhost:8080/api/intentos
```

`/api/usuarios` muestra los tres perfiles demo sin claves. Cuando el teléfono sincroniza, la lista pasa a cuatro o cinco perfiles, incluido el usuario creado desde la app. Las marcas, las solicitudes y los intentos incluyen el nombre del trabajador y la fecha legible en hora de Chile.

Un usuario creado en el teléfono no aparece en el servidor hasta que WorkManager sincroniza. Si el backend se reinicia antes de esa sincronización, vuelven a aparecer solo los tres perfiles demo.

Si en los registros del servidor aparece un `GET /api/health` cada 5 segundos, es el healthcheck de Render o de Docker, no la app.

### Conectar el teléfono por USB

El APK release solo acepta HTTPS. Para usar el backend local por HTTP necesitas un APK debug.

Con el teléfono conectado y la depuración USB activa:

```powershell
adb reverse tcp:8080 tcp:8080
gradlew.bat assembleDebug -PsmartvoltApiUrl=http://127.0.0.1:8080/
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

En la app abre `Servidor` y escribe:

```text
http://127.0.0.1:8080/
```

Toca `Probar`, espera `Conexión OK`, toca `Guardar` y vuelve a la app. El login sigue siendo local.

### Conectar el teléfono por Wi-Fi

1. En el PC ejecuta `ipconfig` y anota la IPv4 de Wi-Fi o Ethernet.
2. Compila el APK debug con esa IP:

```powershell
gradlew.bat assembleDebug -PsmartvoltApiUrl=http://192.168.1.36:8080/
```

3. Instala el APK debug y abre `Servidor`.
4. Escribe `http://192.168.1.36:8080/`.
5. Toca `Probar`, `Guardar` y usa la app.

Si el navegador del teléfono no carga, permite el puerto 8080 en el firewall de Windows:

```powershell
New-NetFirewallRule -DisplayName "SmartVolt API 8080" -Direction Inbound -Protocol TCP -LocalPort 8080 -Action Allow -Profile Any
```

El teléfono y el PC deben estar en la misma red. Si la red del lugar bloquea la comunicación entre dispositivos, usa el cable USB con `adb reverse`.

El release no acepta `http://IP_DEL_PC:8080/`. Si intentas guardar esa URL en el release, la app la rechaza porque el manifiesto release tiene `usesCleartextTraffic=false`.

## 3. Backend con Docker

Si el PC tiene Docker Desktop:

```powershell
cd Svolt\Codigo
docker compose up --build -d
```

Comprueba:

```text
http://localhost:8080/api/health
http://localhost:8080/swagger-ui/index.html
```

Para detenerlo:

```powershell
docker compose down
```

El `Dockerfile`, el `docker-compose.yml` y el `render.yaml` están en el repositorio. En este entorno no había Docker instalado, así que el contenedor no se pudo probar aquí. La alternativa sin Docker es `run-backend.bat`.

## 4. Abrir el proyecto en Android Studio

1. Clona el repositorio.
2. Abre la carpeta raíz en Android Studio.
3. Usa JDK 17 para Gradle.
4. Crea `local.properties` con la ruta del SDK de Android:

```properties
sdk.dir=C\:\\Users\\TU_USUARIO\\AppData\\Local\\Android\\Sdk
```

5. Compila:

```bat
gradlew.bat testDebugUnitTest assembleDebug
```

Para generar el APK release:

```bat
gradlew.bat assembleRelease -PsmartvoltApiUrl=https://smartvolt-api-joaquin.onrender.com/
```

El APK queda en:

```text
app\build\outputs\apk\release\app-release.apk
```

El proyecto incluye el keystore y `keystore.properties`, así que la firma funciona en otro PC. No copies una versión debug sobre la release si Android rechaza la instalación por firma distinta; desinstala primero la versión anterior.

## 5. Qué hace cada perfil

- Administrador: administra usuarios locales, faena, horas extra y registro del mes.
- Capataz: revisa su cuadrilla, las marcas y las solicitudes.
- Obrero: registra entrada y salida, consulta su historial y pide horas extra.
- Supervisor: revisa usuarios y reporte en modo lectura.

El supervisor existe como rol y se puede crear desde la administración local.

## 6. Dónde quedan los datos

En el teléfono:

- `usuarios`: los tres perfiles y los usuarios que cree el administrador.
- `faenas`: la faena configurada.
- `asistencias`: las marcas, primero con estado `PENDIENTE`.
- `intentos_asistencia`: los intentos fallidos por geocerca, GPS, baliza, permisos, duplicado o error de guardado.
- `solicitudes`: las solicitudes de horas extra.

La base local de Room se crea al abrir la app. La migración 2 a 3 conserva los datos y solo agrega la tabla de intentos. Una base anterior a la versión 2 se recrea y vuelve a cargar la semilla.

En el backend:

- SQLite con `faenas`, `usuarios`, `asistencias`, `intentos_asistencia` y `solicitudes_horas_extra`.
- La tabla `usuarios` guarda solo perfiles saneados: id, nombre, correo, rol, faena,
  capataz, activo y creadoMillis. No tiene columnas de clave, hash ni PIN.
- No hay login remoto ni token. La app sigue autenticando contra Room.
- La base local del backend se puede borrar sin afectar los datos del teléfono.
- Al arrancar se siembran los tres perfiles demo para que `/api/usuarios` no aparezca vacío.

Las marcas, los intentos y las solicitudes pendientes se envían con WorkManager cuando hay red y el backend está configurado. Al abrir la app se programa una sincronización inicial. El worker envía primero los usuarios saneados, después las marcas, los intentos y las solicitudes, y al final la faena. Si no hay red o backend, la app sigue funcionando con Room y las claves nunca salen del teléfono.

## 7. Pruebas y artefactos

Hay 56 pruebas automatizadas:

- 26 de app.
- 30 de backend.

```bat
gradlew.bat testDebugUnitTest
cd backend
gradlew.bat test
```

Artefactos finales:

| Archivo | Uso | Tamaño final |
|---|---|---|
| app-release.apk | Aplicación Android firmada, solo HTTPS | 13.841.439 bytes |
| smartvolt-api.jar | Backend opcional de sincronización | 40.867.705 bytes |

Las copias de `entrega/` pueden variar en pocos bytes si no se reemplazaron después de la última compilación. El APK release está firmado con esquema V2 y certificado `CN=SmartVolt`.

## 8. Problemas frecuentes

La app no inicia sesión:
revisa que estés usando una de las cuentas locales. El backend no valida el login.

La sincronización queda pendiente:
revisa la URL en `Servidor`, abre `/api/health` en el navegador del teléfono y confirma que el backend esté corriendo.

El release rechaza una URL HTTP:
es correcto. El release solo acepta HTTPS. Para el backend local por HTTP compila e instala el APK debug.

`Port 8080 was already in use`:
cierra el proceso que ocupa el puerto o cambia el puerto al arrancar el jar.

Docker no está instalado:
usa `run-backend.bat`. El backend no necesita Docker para funcionar.

El teléfono no ve el PC por Wi-Fi:
usa `adb reverse tcp:8080 tcp:8080` y la URL `http://127.0.0.1:8080/` con el APK debug.

`/api/usuarios` muestra solo tres perfiles:
el usuario creado en el teléfono todavía no se sincronizó. Abre la app, usa `Sincronizar ahora` o espera a WorkManager.

`/api/intentos` devuelve 404 en Render:
la instancia pública todavía no tiene desplegada esta versión. Haz Manual Deploy del backend actual.

## 9. Archivos de la entrega

| Archivo | Uso | Tamaño |
|---|---|---|
| Svolt-Asistencia.apk | Aplicación Android firmada, release solo HTTPS | 13.841.443 bytes en la copia de entrega; 13.841.439 en el build final |
| smartvolt-api.jar | Backend opcional de sincronización | 40.859.095 bytes en la copia de entrega; 40.867.705 en el build final |
| run-backend.bat | Arranca el backend con Java | - |
| keystore.properties | Credenciales de firma de demostración | - |
| smartvolt-release.jks | Keystore de la entrega | - |
| README-EJECUCION.md | Este documento | - |
| README-EXAMEN.md | Resumen para la entrega | - |
| Svolt-Guion-Exposicion.docx / .pdf | Guion de la presentación | - |
