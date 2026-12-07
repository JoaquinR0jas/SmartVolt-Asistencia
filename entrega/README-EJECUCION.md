# Cómo ejecutar Svolt

Svolt tiene dos formas de uso:

1. Solo la app. Funciona sin backend, con las cuentas, la faena y los datos guardados en el teléfono.
2. La app con el backend de Render. El backend ya está publicado y sirve para sincronizar usuarios, marcas, intentos, solicitudes y la faena.

## 1. Lo más rápido: solo la app

1. Instala `Svolt-Asistencia.apk` en el teléfono.
2. Abre la aplicación.
3. Inicia sesión con una de las cuentas locales:

| Rol | Correo | Clave |
|---|---|---|
| Administrador | joaq.rojasl@duocuc.cl | admin1234 |
| Capataz | capataz@smartvolt.cl | demo1234 |
| Obrero | obrero@smartvolt.cl | demo1234 |

No necesitas backend ni configurar una URL para entrar.

La app ya trae la faena FAENA-DEMO-01, los tres perfiles y el resto de las pantallas. No trae marcas de ejemplo.

Las marcas se guardan en Room dentro del teléfono y quedan con estado pendiente. Cuando hay red, WorkManager las envía al backend de Render. Si la sincronización falla, la marca, el intento o la solicitud siguen en el teléfono.

## 2. Backend publicado en Render

El backend no autentica usuarios y no pide token. Solo recibe y muestra datos.

```text
https://smartvolt-api-joaquin.onrender.com/
```

Comprueba la salud:

```text
https://smartvolt-api-joaquin.onrender.com/api/health
```

Debe responder:

```json
{"status":"ok"}
```

Swagger queda en:

```text
https://smartvolt-api-joaquin.onrender.com/swagger-ui/index.html
```

Las listas para revisar desde el navegador son:

```text
https://smartvolt-api-joaquin.onrender.com/api/usuarios
https://smartvolt-api-joaquin.onrender.com/api/asistencias
https://smartvolt-api-joaquin.onrender.com/api/solicitudes
https://smartvolt-api-joaquin.onrender.com/api/intentos
```

`/api/usuarios` muestra los tres perfiles demo sin claves. Cuando el teléfono sincroniza, la lista pasa a cuatro o cinco perfiles, incluido el usuario creado desde la app. Las marcas, las solicitudes y los intentos incluyen el nombre del trabajador y la fecha legible en hora de Chile.

Un usuario creado en el teléfono no aparece en el servidor hasta que WorkManager sincroniza. Si el backend se reinicia antes de esa sincronización, vuelven a aparecer solo los tres perfiles demo.

Si en los registros del servidor aparece un `GET /api/health` cada 5 segundos, es el healthcheck de Render, no la app.

Render puede dormir la instancia gratuita. Si la primera petición tarda, es normal: se despierta y las siguientes responden.

Docker queda solo como alternativa opcional de despliegue. El repositorio incluye `backend/Dockerfile`, `docker-compose.yml` y `render.yaml`, pero no se usa un contenedor local en esta entrega.

## 3. Abrir el proyecto en Android Studio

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

## 4. Qué hace cada perfil

- Administrador: es el único que administra Usuarios y cambia la faena. También ve Panel de faena, Registro del mes y Horas extra.
- Capataz: ve Mi cuadrilla, Panel de faena y Registro del mes.
- Obrero: marca su asistencia y solicita horas extra.

Esos son los únicos roles del sistema.

## 5. Dónde quedan los datos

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
- La base del backend se puede borrar sin afectar los datos del teléfono.
- Al arrancar se siembran los tres perfiles demo para que `/api/usuarios` no aparezca vacío.

Las marcas, los intentos y las solicitudes pendientes se envían con WorkManager cuando hay red. Al abrir la app se programa una sincronización inicial. El worker envía primero los usuarios saneados, después las marcas, los intentos y las solicitudes, y al final la faena. Si no hay red o el backend no responde, la app sigue funcionando con Room y las claves nunca salen del teléfono.

## 6. Pruebas y artefactos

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
| smartvolt-api.jar | Backend de sincronización | 40.867.689 bytes |

El código final está en el commit `c44282a`. El commit de documentación todavía no existe. El APK release está firmado con esquema V2 y certificado `CN=SmartVolt`.

## 7. Problemas frecuentes

La app no inicia sesión:
revisa que estés usando una de las cuentas locales. El backend no valida el login.

La sincronización queda pendiente:
abre la app y usa `Sincronizar ahora`, o espera a WorkManager. La URL del release ya apunta a Render.

La primera petición a Render tarda:
la instancia gratuita estaba dormida. Espera unos segundos y vuelve a cargar.

`/api/usuarios` muestra solo tres perfiles:
el usuario creado en el teléfono todavía no se sincronizó. Abre la app y usa `Sincronizar ahora`.

`/api/intentos` devuelve 404:
la instancia de Render todavía no tiene esta versión. Revisa el despliegue en Render.

Android rechaza la instalación por firma distinta:
desinstala la versión anterior y vuelve a instalar el APK release.

## 8. Archivos de la entrega

| Archivo | Uso | Tamaño |
|---|---|---|
| Svolt-Asistencia.apk | Aplicación Android firmada, release solo HTTPS | 13.841.439 bytes |
| smartvolt-api.jar | Backend de sincronización | 40.867.689 bytes |
| keystore.properties | Credenciales de firma de demostración | - |
| smartvolt-release.jks | Keystore de la entrega | - |
| README-EJECUCION.md | Este documento | - |
| README-EXAMEN.md | Resumen para la entrega | - |
| Svolt-Guion-Exposicion.docx / .pdf | Guion de la presentación | - |
