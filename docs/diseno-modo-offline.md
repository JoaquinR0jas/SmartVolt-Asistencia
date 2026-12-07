# Modo local offline y backend de sincronización

## Objetivo

SmartVolt debe abrirse y funcionar sin backend. Los tres perfiles, la faena, las marcas y las solicitudes de horas extra viven primero en Room. El backend queda como un destino de sincronización, no como requisito para iniciar sesión ni para mirar el historial.

Esto sigue la idea del proyecto de Camila: semilla local, Room como fuente de verdad y sincronización en segundo plano. No se copia su arquitectura completa con Hilt y flavors, ni su backend Node. Se adapta el patrón a las capas simples y al backend Spring Boot que ya tiene el proyecto.

## Decisiones

- Room es la fuente principal de la app.
- El login es local, con correo, contraseña y las tres cuentas sembradas.
- La app no pide token ni valida el login contra el backend.
- Cada marca se guarda primero en Room y queda pendiente de sincronización.
- WorkManager intenta enviar las marcas, las solicitudes y los cambios de faena cuando hay red.
- El backend deja de autenticar usuarios y de administrar cuentas. Solo recibe y guarda datos de sincronización.
- La app conserva sus pantallas, roles, geocerca, BLE, horas extra, reporte, CSV, PDF, clima y Swagger del backend.
- Los datos iniciales son los tres perfiles y la faena. No se siembran marcas ficticias para no ensuciar el reporte.

## Arquitectura local

La app mantiene las capas actuales:

```text
modelo/
viewmodel/
ui/view/
ui/components/
util/
datos/local/
datos/repositorio/
sync/
```

Se agregan dos piezas:

- `datos/repositorio/RepositorioLocal.kt`: operaciones de usuarios, faena, marcas y solicitudes contra Room.
- `sync/SyncWorker.kt` y `sync/ProgramadorSync.kt`: envío en segundo plano y programación del trabajo.

No se agrega Hilt. Las dependencias se siguen pasando por constructor o por fábricas simples, como en el proyecto actual.

## Modelo local

Se reutiliza la base Room actual y se sube de versión. Las tablas quedan así:

### usuarios

```text
id TEXT PRIMARY KEY
nombre TEXT
correo TEXT UNIQUE
claveHash TEXT
rol TEXT
faenaId TEXT
capatazId TEXT NULL
activo INTEGER
creadoMillis INTEGER
```

Los tres registros iniciales son:

```text
ADM-001  Joaquin Rojas     joaq.rojasl@duocuc.cl  ADMIN
CAP-001  Julian Silva      capataz@smartvolt.cl   CAPATAZ
OBR-001  Valentina Vargas  obrero@smartvolt.cl    OBRERO, capatazId CAP-001
```

Las claves de demostración son `admin1234` para el administrador y `demo1234` para capataz y obrero. En la base se guarda un hash, no la clave escrita.

### faenas

Se mantienen los campos actuales: `siteId`, `name`, `address`, `latitude`, `longitude`, `radiusMeters`, `perimeterVersion`, `active`.

La faena inicial es `FAENA-DEMO-01`, Faena Andes, Camino a Farellones km 12, coordenadas -33.3500 y -70.5200, radio 300 metros.

### asistencias

Se mantienen los campos actuales: `id`, `workerId`, `siteId`, `timestampMillis`, `type`, `latitude`, `longitude`, `accuracyMeters`, `beaconId`, `rssi`, `mockSignal`, `syncState`.

`syncState` pasa a tener dos valores útiles:

```text
PENDIENTE
SINCRONIZADA
```

Un error de sincronización no borra la marca. La deja pendiente y muestra el mensaje en la pantalla.

### solicitudes_horas_extra

Se mantienen los campos actuales y se agrega `syncState`. La solicitud se crea y se aprueba localmente. Después se envía al backend.

## Semilla local

Se agrega `app/src/main/assets/seed.json` con:

- versión de la semilla;
- los tres usuarios;
- la faena inicial.

La carga ocurre una sola vez, cuando la tabla `usuarios` está vacía. La clase `SemillaLocal` lee el JSON, calcula el hash de las claves y guarda todo en Room dentro de una transacción. Si la base ya tiene usuarios, no se vuelve a sembrar ni se duplican correos.

La semilla no reemplaza datos existentes. Si el administrador crea o desactiva un usuario, ese cambio se conserva.

## Login local

`LoginViewModel` deja de llamar a `AuthRepository` remoto. El flujo queda así:

1. La app verifica si la semilla ya se cargó.
2. Busca el correo en la tabla `usuarios`.
3. Compara el hash de la contraseña.
4. Revisa que el usuario esté activo.
5. Guarda la sesión en `Sesion` y en SharedPreferences.
6. Entra al contenedor principal.

La sesión guarda el `workerId`. Al abrir la app de nuevo, el splash puede restaurar la sesión y entrar directo. Si el usuario cierra sesión, se borra el identificador guardado.

La pantalla de login muestra una tarjeta con las tres cuentas de demostración. No muestra chips que llamen al backend.

## Registro, perfil y recuperación

Estas pantallas también pasan a Room:

- Registro: crea un usuario OBRERO local, activo, con la faena actual y un capataz si se selecciona.
- Perfil: actualiza nombre y contraseña del usuario de la sesión.
- Recuperación: no envía correos. Muestra el mensaje de que el administrador debe restablecer la clave desde Usuarios. El administrador puede asignar una clave temporal local.

La recuperación por correo real queda fuera de esta etapa porque no hay servidor de correo.

## Marcas y sincronización

El flujo de una marca es:

1. La persona toca Registrar entrada o Registrar salida.
2. Se valida la geocerca, la ubicación y la baliza como ahora.
3. La marca se inserta en Room con `syncState = PENDIENTE`.
4. La pantalla confirma que la marca quedó guardada en el teléfono.
5. `ProgramadorSync` encola `SyncWorker` con la restricción de red.
6. `SyncWorker` lee las marcas pendientes en lotes de 50 y las envía al backend.
7. Si el backend responde correctamente, las marcas pasan a `SINCRONIZADA`.
8. Si falla, siguen pendientes y WorkManager reintenta con backoff exponencial.

La sincronización también se puede disparar desde el botón `Sincronizar ahora` de la pantalla de inicio o de Gestión. Si no hay URL de servidor configurada, la app sigue funcionando y muestra `Servidor no configurado`.

Las solicitudes de horas extra siguen el mismo camino. La faena se guarda local y se envía con `PUT` cuando cambia.

## Backend simplificado

Se eliminan de la app y del backend:

- login remoto;
- token Bearer;
- sesiones del servidor;
- endpoints de usuarios;
- recuperación de clave por correo;
- interceptores de autorización.

El backend conserva la base SQLite y se reduce a sincronización:

```text
GET  /api/health
GET  /api/faenas/{siteId}
POST /api/sync/marcas
POST /api/sync/solicitudes
PUT  /api/sync/faena
```

`POST /api/sync/marcas` recibe una lista de marcas y es idempotente por `id`. `POST /api/sync/solicitudes` recibe las solicitudes nuevas o modificadas y también es idempotente. `PUT /api/sync/faena` guarda la faena local y responde con la versión aceptada.

Los endpoints no piden token. Para un entorno académico se acepta esa simplificación. En un entorno real habría que poner una clave de sincronización o mantener autenticación.

Swagger sigue disponible en `/swagger-ui/index.html` y documenta los nuevos endpoints.

## Cambios en pantallas

- Login: autenticación local y tarjeta de las tres cuentas.
- Inicio: muestra el estado de sincronización y el botón `Sincronizar ahora`.
- Asistencia: guarda local y avisa `Marca guardada. Pendiente de sincronizar`.
- Historial: lee Room, no la API.
- Panel: lee Room.
- Horas extra: crea y decide en Room; la sincronización es posterior.
- Faena: edita en Room y programa el envío.
- Usuarios: lista y crea usuarios locales; el administrador puede desactivar y restablecer claves.
- Registro, perfil y recuperación: adaptados a Room.
- Reporte, CSV y PDF: calculan desde Room.
- Clima: sigue usando Open-Meteo; si no hay red, muestra el aviso correspondiente.

## Manejo de errores

- Si falla el login local, se muestra `Correo o contraseña incorrectos`.
- Si el usuario está inactivo, se muestra `La cuenta está desactivada`.
- Si falla la sincronización, la marca no se pierde y queda pendiente.
- Si el backend no está configurado, la app no bloquea ninguna función local.
- Si el backend responde un error, se conserva el lote y se reintenta.
- Si la base local está vacía, se carga la semilla una sola vez.

## Migración

La base Room sube de versión y se recrea con `fallbackToDestructiveMigration`. Es aceptable porque la app pasa a tener datos locales nuevos y la semilla vuelve a cargar los tres perfiles. Se advierte que las marcas locales anteriores se pierden al instalar esta versión.

La base del backend se conserva. Las tablas de usuarios del backend pueden quedar sin uso; no se necesita migración destructiva del servidor.

## Pruebas

Se mantiene el alcance de 56 pruebas: 26 de app y 30 de backend.

- 12 de app: geocerca, reporte, semilla local, login local y sincronización pendiente.
- 8 de backend: health, faena, lote de marcas, lote de solicitudes, idempotencia y errores.

Las pruebas de app no necesitan backend ni emulador. Las de backend usan Spring Boot Test y SQLite temporal.

## Criterios de aceptación

- La app se instala y abre sin backend.
- Se puede iniciar sesión con las tres cuentas.
- La app muestra la faena y los datos locales.
- Se puede registrar una marca sin red y queda pendiente.
- WorkManager envía la marca cuando hay backend y red.
- El historial y el reporte muestran los datos locales.
- El administrador puede crear y desactivar usuarios locales.
- El backend solo recibe sincronización y no exige login.
- Swagger muestra los endpoints nuevos.
- La app no pierde marcas cuando falla una sincronización.

## Fuera de alcance

- Copiar el backend Node de Camila.
- Copiar Hilt, flavors o la pantalla de sensores falsos.
- Implementar correo real para recuperación.
- Resolver conflictos entre dos dispositivos que editan la misma faena al mismo tiempo.
- Autenticación del backend en producción.

## Revisión pendiente

Antes de implementar hay que confirmar dos puntos:

1. ¿Los datos iniciales incluyen solo los tres perfiles y la faena, o también algunas marcas de ejemplo para que el reporte no aparezca vacío?
2. ¿Se acepta que el backend de sincronización quede sin token, como versión académica simplificada, o se mantiene una clave fija de sincronización?
