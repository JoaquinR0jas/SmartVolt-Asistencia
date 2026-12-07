# Guion de exposición Svolt

## 1. Ficha de la presentación

- Asignatura: DSY1105, Desarrollo de Aplicaciones Móviles.
- Proyecto: Svolt, control de asistencia en faena.
- Nombre visible de la app: Svolt. Paquete interno: `cl.smartvolt.asistencia`.
- Integrantes: Joaquín Rojas, Julián Silva y Valentina Vargas.
- Duración: 15 minutos de exposición y 5 minutos de preguntas.
- Formato: demo local en el teléfono, sin backend, y demo opcional de sincronización. Swagger se muestra en el PC.
- Respaldo: APK instalado, capturas de la demo y el jar del backend en la carpeta de entrega.

Svolt es una aplicación Android para registrar la entrada y la salida de trabajadores en una faena. El teléfono pide ubicación y una baliza Bluetooth cercana, valida que el trabajador esté dentro del radio configurado y guarda la marca en Room. La app abre y funciona sin backend: los usuarios, la faena, las marcas y las solicitudes viven primero en el teléfono. El backend Spring Boot es opcional y solo sincroniza. El administrador crea y desactiva usuarios, el capataz revisa su cuadrilla, el supervisor consulta el panel y el reporte, y el obrero marca su asistencia y pide horas extra. El clima de la faena se consulta en Open-Meteo.

El estado real del proyecto para la defensa:

- 56 pruebas automatizadas: 26 de app y 30 de backend, todas en verde.
- No hay un reporte de cobertura fresco de esta versión. No se declara un porcentaje.
- APK final de 13.841.439 bytes y jar de 40.867.705 bytes, generados con JDK 17 desde el commit 5394d08.
- No se probó en un teléfono físico en esta pasada. GPS, Bluetooth y la interfaz se prueban a mano en el dispositivo. La cámara no forma parte del flujo actual de la app.
- Docker está declarado en `backend/Dockerfile`, `docker-compose.yml` y `render.yaml`, pero no se pudo levantar porque Docker no estaba instalado en este entorno. No se debe afirmar que el contenedor está probado.
- El despliegue en Render lo hace el usuario con Manual Deploy. La instancia pública debe redesplegarse para publicar esta versión.
- La sincronización necesita que el teléfono alcance la URL del backend. Si no la alcanza, la app sigue funcionando y las marcas quedan pendientes.

## 2. Antes de presentar

### 2.1 Decidir el alcance de la demo

Hay dos demos y conviene ensayar las dos:

1. Demo local, siempre disponible: abrir la app, entrar con las cuentas locales, mostrar la faena, registrar una marca, verla pendiente, abrir el historial y el reporte. No necesita backend.
2. Demo de sincronización, opcional: levantar el backend, configurar la URL en Servidor, mostrar health y Swagger, y ver una marca pasar de `PENDIENTE` a `SINCRONIZADA`.

Si el tiempo o la red fallan, la demo local es la principal. La sincronización se muestra solo si el backend ya respondió antes de la exposición.

### 2.2 Revisión del PC

1. Encender el PC y conectarlo a la misma red Wi-Fi que el teléfono, solo si se usará la sincronización por Wi-Fi.
2. Abrir una terminal en la carpeta del proyecto.
3. Verificar que Java 17 esté disponible:

```powershell
java -version
```

Debe mostrar una versión 17. Si no aparece, usar el JDK instalado:

```powershell
$env:JAVA_HOME = "C:\Users\juako\.jdks\jdk-17.0.20.1+1"
```

4. Probar el arranque del backend desde la carpeta de entrega:

```powershell
cd C:\Users\juako\Desktop\Svolt\Codigo\entrega
.\run-backend.bat
```

La ventana debe mostrar el puerto 8080 y el mensaje de que el backend solo sincroniza. No cerrar esa ventana durante la demo.

5. Probar la salud del backend en otra terminal:

```powershell
Invoke-RestMethod http://localhost:8080/api/health
```

Debe responder `status: ok`.

6. Abrir Swagger en el navegador:

```text
http://localhost:8080/swagger-ui/index.html
```

7. Anotar la IP local del PC para el teléfono:

```powershell
ipconfig
```

Buscar la IPv4 de la Wi-Fi, por ejemplo `192.168.1.36`.

8. Verificar el APK que se va a instalar:

```powershell
adb devices
adb install -r "C:\Users\juako\Desktop\Svolt\Codigo\entrega\Svolt-Asistencia.apk"
```

9. Abrir la app una vez y dejarla en la pantalla de login. Así se comprueba que arranca y que no hay un error de instalación.

### 2.3 Revisión del teléfono

1. Instalar el APK desde la carpeta `entrega` o desde el escritorio.
2. Aceptar la instalación de aplicaciones de origen desconocido si Android la pide.
3. Abrir la app y comprobar que el login muestra las tres cuentas locales.
4. Dar permiso de ubicación y de notificaciones.
5. Activar el GPS del teléfono.
6. Para la baliza, preparar un segundo teléfono con nRF Connect o Locate Beacon y encender un iBeacon o un Eddystone. La app acepta cualquier iBeacon o el UUID de laboratorio configurado.
7. Si no hay baliza física, no inventar una marca. Mostrar el bloqueo del botón y explicar que la marca se habilita solo cuando la baliza aparece.

### 2.4 Ensayo de la demo local

1. Activar modo avión o apagar la Wi-Fi y los datos.
2. Abrir la app y entrar con `obrero@smartvolt.cl` y `demo1234`.
3. Comprobar que la faena `FAENA-DEMO-01` aparece aunque no haya red.
4. Abrir Asistencia y verificar presencia.
5. Registrar una marca de entrada y comprobar el mensaje `Marca guardada. Pendiente de sincronizar`.
6. Abrir Historial y confirmar que la marca aparece.
7. Cerrar sesión, entrar como administrador y abrir Gestión, Registro del mes.
8. Confirmar que el reporte incluye la marca recién creada.
9. Volver a dejar la app en el estado de partida. Si se quiere una demo limpia, borrar los datos de la app desde Android y volver a abrirla para que la semilla se cargue otra vez.

### 2.5 Plan B

- Si el teléfono no conecta a la IP del PC, usar `adb reverse tcp:8080 tcp:8080` y la URL `http://127.0.0.1:8080/`.
- Si no hay baliza, mostrar la pantalla de Asistencia con el aviso de baliza no encontrada y explicar la regla. Para la marca pendiente, usar una marca registrada antes de la exposición o el respaldo en capturas.
- Si no hay internet, mostrar el clima con error y explicar que el resto de la app sigue funcionando con Room.
- Si el proyector falla, usar el PDF de este guion y las capturas de la entrega.
- Si el backend no arranca, usar la demo local y dejar la sincronización como demostración explicada, no como promesa en vivo.

## 3. Reparto y tiempos

| Minuto | Quién | Tema |
|---|---|---|
| 0:00 a 1:30 | Joaquín | Apertura, problema, objetivo y decisión offline |
| 1:30 a 3:30 | Julián | App, pantallas, login local y recorrido del trabajador |
| 3:30 a 5:30 | Valentina | Room, semilla, claves, sesión y WorkManager |
| 5:30 a 8:30 | Julián | Demo local: faena, marca pendiente, historial y reporte |
| 8:30 a 11:00 | Joaquín | Backend de sincronización, Swagger, seguridad y límites |
| 11:00 a 13:00 | Valentina | Reporte mensual, CSV, PDF y pruebas |
| 13:00 a 15:00 | Joaquín | Limitaciones, aprendizajes y cierre |

La idea es que los tres hablen, que la demo ocurra en el medio y que el cierre no se coma las preguntas. La demo local no depende de la red; la de sincronización se intenta solo si el backend ya está arriba.

## 4. Guion palabra por palabra

### 4.1 Apertura, Joaquín, 0:00 a 1:30

"Buenos días. Somos Joaquín, Julián y Valentina, y presentamos Svolt, una aplicación Android para controlar la asistencia de trabajadores en una faena.

El problema que elegimos es simple: en una obra o faena la asistencia se anota en papel, en planillas o en un grupo de mensajes. Eso permite errores, marcas duplicadas y discusiones sobre quién llegó y a qué hora. Nuestra solución registra la entrada y la salida desde el teléfono, con ubicación GPS y una baliza Bluetooth cerca del punto de marcaje. La marca solo se guarda si el trabajador está dentro del radio de la faena y si la baliza está presente.

La decisión más importante de esta versión es que la app funciona sin backend. Los usuarios, la faena y las marcas viven primero en Room, dentro del teléfono. El backend Spring Boot queda como un destino opcional de sincronización. Eso permite abrir la app en terreno, sin señal, y no perder la marca. La app tiene cuatro roles: administrador, supervisor, capataz y obrero. El administrador administra usuarios locales, el capataz ve su cuadrilla, el supervisor consulta el panel y el reporte, y el obrero marca su asistencia y solicita horas extra. El clima se obtiene de Open-Meteo."

### 4.2 App y recorrido, Julián, 1:30 a 3:30

"La app tiene un arranque con splash, un login local y un contenedor principal con cuatro pestañas: Inicio, Asistencia, Historial y Gestión.

El login no llama al backend. La app busca el correo en la tabla local de usuarios, compara la contraseña con un hash PBKDF2 y sal, revisa que la cuenta esté activa y guarda la sesión en SharedPreferences. En la pantalla aparecen tres cuentas de demostración: administrador, capataz y obrero. Al tocar una, se completa el formulario. Si se cierra la app y se vuelve a abrir, la sesión se restaura.

En Inicio el trabajador ve su jornada de hoy, la faena actual, la entrada, la salida y el estado de sincronización. En Asistencia se piden los permisos, se lee el GPS, se busca la baliza y se muestra la distancia al centro de la faena. Si el trabajador está fuera del radio, el botón queda bloqueado y aparece un mensaje con los metros de distancia. En Historial se ven las marcas guardadas en el teléfono, con filtros por entrada y salida. En Gestión cada rol ve sus tarjetas: el obrero ve Horas extra; el capataz ve Panel y Mi cuadrilla; el administrador ve Panel, Faena, Usuarios, Registro del mes y Horas extra; el supervisor ve Panel, Registro, Usuarios en modo lectura y Mi perfil.

El diseño es azul y blanco, con tarjetas, estados y mensajes claros. La app funciona en Android desde la versión 7.0."

### 4.3 Roles, datos y sincronización, Valentina, 3:30 a 5:30

"La fuente principal es Room. La app guarda en el teléfono los usuarios, la faena, las asistencias y las solicitudes de horas extra. No es una caché de un servidor: es la base que la app usa para iniciar sesión, mostrar el historial, calcular el reporte y trabajar sin red.

La base se siembra una sola vez, cuando la tabla de usuarios está vacía. Se cargan tres perfiles y la faena `FAENA-DEMO-01`, Faena Andes, con centro en -33.3500 y -70.5200 y un radio de 300 metros. No se cargan marcas de ejemplo, para que el reporte no aparezca con datos falsos. Las claves de demostración son `admin1234` para el administrador y `demo1234` para capataz y obrero. En la base se guarda un hash PBKDF2 con sal, no la clave escrita.

El modelo mantiene usuarios, faenas, asistencias y solicitudes. Los usuarios tienen rol, faena y, en el caso del obrero, un capataz asignado. El administrador crea, desactiva y restablece claves locales. El registro, la recuperación y el perfil también trabajan contra Room. La recuperación no envía correo: muestra que el administrador debe restablecer la clave.

Cada marca nace con estado `PENDIENTE`. WorkManager la envía en segundo plano cuando hay red y el backend está configurado. Si no hay red o la sincronización falla, la marca queda en el teléfono y se reintenta después. Cuando la marca no se puede concretar por geocerca, GPS, baliza, permisos, duplicado, secuencia o error de guardado, se guarda un intento fallido con el motivo. La sincronización usa lotes de 50, backoff exponencial e idempotencia por identificador. Un usuario creado en el teléfono no aparece en el backend hasta que WorkManager sincroniza. La API externa es Open-Meteo: se consulta con Retrofit y se muestra el clima de la faena en Inicio. Si Open-Meteo falla, la app no se cae."

### 4.4 Demo local, Julián, 5:30 a 8:30

"Ahora muestro el flujo principal sin backend. El teléfono está en modo avión para que quede claro que la app no depende de la red.

Abro la app y entro con la cuenta del obrero, `obrero@smartvolt.cl` y `demo1234`. La app abre directo en Inicio y muestra la faena `FAENA-DEMO-01`, aunque no haya servidor configurado. El clima puede aparecer con aviso de error; eso es esperado, porque Open-Meteo sí necesita internet. El resto de la app funciona igual.

Voy a Asistencia. La app pide permiso de ubicación y de notificaciones. Toco Verificar presencia. La pantalla muestra la precisión del GPS, la distancia al centro de la faena y el estado de la baliza. Si la baliza no aparece, el botón de registrar entrada queda deshabilitado. Esto es intencional: no queremos que una marca se guarde solo porque el GPS dijo que sí.

Cuando la ubicación está dentro del radio y la baliza aparece, se habilita Registrar entrada. Al tocar, la marca se guarda primero en Room y la pantalla confirma: `Marca guardada. Pendiente de sincronizar`. La tarjeta cambia a entrada registrada y el contador de pendientes sube. No se envía nada al backend en este momento, porque no hay servidor configurado.

Abro Historial y muestro la marca recién creada. Después cierro sesión y entro como administrador, `joaq.rojasl@duocuc.cl` y `admin1234`. En Gestión abro Registro del mes. El reporte se calcula desde Room y ya incluye la marca del obrero. También puedo abrir Horas extra y crear una solicitud con fecha, hora de inicio, hora de término y motivo. La solicitud queda pendiente y también se guarda local.

Si el profesor pide ver el bloqueo, me muevo fuera del radio o apago la baliza. La app muestra el mensaje y no guarda nada. Esa es la diferencia con una app que solo advierte: la geocerca y la baliza son condiciones, no decoración.

Si en este equipo no hay baliza, muestro el botón bloqueado y explico la regla. Para la marca pendiente uso una marca registrada antes de la exposición y digo con claridad que se grabó con la baliza encendida. No simulo una marca en vivo."

### 4.5 Backend de sincronización, Swagger y seguridad, Joaquín, 8:30 a 11:00

"El backend es un microservicio Spring Boot 3.5.7 con Java 17, JdbcTemplate y SQLite. Corre en el puerto 8080 y ya no autentica usuarios. Su única responsabilidad es recibir datos de sincronización.

Las rutas son once: `GET /api/health`, `GET /api/faenas/{siteId}`, `GET /api/usuarios`, `GET /api/asistencias`, `GET /api/solicitudes`, `GET /api/intentos`, `POST /api/sync/usuarios`, `POST /api/sync/marcas`, `POST /api/sync/solicitudes`, `POST /api/sync/intentos` y `PUT /api/sync/faena`. No hay login, autenticación remota ni token. La app no pide credenciales al servidor para entrar. El backend sí guarda una tabla `usuarios` con perfiles saneados para que la lista se vea en el navegador: id, nombre, correo, rol, faena, capataz, activo, creadoMillis y fechaCreacion. No tiene claves, hashes ni PIN; esos datos se quedan en el teléfono. Al inicio muestra tres perfiles demo y, después de que el teléfono sincroniza, cuatro o cinco, incluido el usuario creado en la app. Si en los registros aparece un `GET /api/health` cada 5 segundos, es el healthcheck de Render o Docker, no la app.

Los lotes de usuarios, marcas, intentos y solicitudes son idempotentes por identificador. Si WorkManager reenvía un lote porque no alcanzó a confirmar la respuesta, el backend no duplica la fila. La app envía primero los usuarios y después las marcas, los intentos y las solicitudes. `PUT /api/sync/faena` guarda la faena local y responde con la versión aceptada. La base del backend es SQLite y se puede borrar sin afectar los datos del teléfono.

Swagger está disponible en `http://localhost:8080/swagger-ui/index.html` y el contrato JSON en `http://localhost:8080/v3/api-docs`. Desde Swagger se pueden probar las rutas sin Authorize, porque el backend no pide token. En Render, las listas se abren directamente en `https://smartvolt-api-joaquin.onrender.com/api/usuarios`, `/api/asistencias`, `/api/solicitudes` y `/api/intentos`. La decisión tiene un costo: en un entorno real habría que agregar una clave de sincronización, mTLS o alguna firma. Para la demo académica se acepta esa simplificación y se dice en voz alta.

Lo que sí conserva la app es el control local: PBKDF2 con sal para las claves, cuentas activas o desactivadas, roles ADMIN, SUPERVISOR, CAPATAZ y OBRERO, y sesión persistida en SharedPreferences. Lo que no hay es autenticación del backend ni validación del trabajador en el servidor. El servidor confía en el lote que envía el teléfono."

### 4.6 Registro mensual, CSV, PDF y pruebas, Valentina, 11:00 a 13:00

"El administrador abre Gestión y entra a Registro del mes. El selector permite moverse entre meses, sin meses futuros. El reporte suma la asistencia y las horas extra aprobadas, muestra los días, las horas, las solicitudes pendientes y los trabajadores con una entrada sin salida. Las horas de una entrada sin salida no se suman hasta completar la jornada. Todo se calcula desde Room, no desde el backend.

El reporte se puede exportar en CSV y en PDF. El CSV usa punto y coma, coma decimal, BOM para Excel y una fila de totales. El PDF es A4, con encabezado, resumen, tabla por trabajador y por día, totales y número de página. La app usa el selector de archivos de Android, así que no pide permisos de almacenamiento.

Sobre las pruebas: quedaron 56. Veintiséis son de la app y cubren geocerca, reporte y CSV, semilla local, login local, sesión revalidada contra Room, migración 2 a 3, sincronización pendiente, orden de envío, intentos, permisos Bluetooth, solicitudes ya decididas y el DTO seguro de usuario. Treinta son del backend y cubren salud, faena, perfiles demo sin claves, sincronización e idempotencia de usuarios, marcas, solicitudes e intentos con nombre y fecha, fechas de Chile, actualización de decisiones, guardado de faena por PUT con versión, errores 400, 404 y 409, límites y migración de usuarios. Todas pasan con `testDebugUnitTest` y `gradlew test`.

No hay un reporte de cobertura fresco de esta versión, así que no voy a dar un porcentaje. Lo que sí está probado son las reglas de geocerca, el cálculo del reporte, la migración, la sesión, los intentos y los endpoints de sincronización. GPS, Bluetooth y la interfaz se prueban a mano en el teléfono."

### 4.7 Limitaciones y cierre, Joaquín, 13:00 a 15:00

"Para cerrar, lo que funciona hoy: app sin backend, login local con tres cuentas, cuatro roles, administración local de usuarios, faena, asistencia con GPS, geocerca y baliza, detección de ubicación simulada, notificaciones, horas extra, historial, panel, reporte, CSV, PDF, clima y sincronización opcional con WorkManager.

Lo que falta o está limitado: el backend de sincronización no tiene autenticación, por decisión de alcance; la app confía en la hora, la ubicación y la baliza que reporta el teléfono; la recuperación de clave es local y no envía correo; La migración 2 a 3 conserva los datos locales; una base anterior a la versión 2 se recrea y vuelve a cargar la semilla; no se probó en un teléfono físico en esta pasada; Docker no se pudo levantar porque no estaba instalado; el despliegue en Render queda para Manual Deploy del usuario; y la sincronización necesita que el teléfono alcance la URL del backend. Lo importante es que las claves nunca salen del teléfono: el backend solo recibe perfiles saneados.

Lo que aprendimos: separar la app del backend, tratar Room como fuente principal y no como caché, usar WorkManager para no perder marcas cuando no hay red, tratar la geocerca como una regla y no como un aviso, y documentar lo que no está terminado. Svolt no es un producto comercial; es una demo académica que resuelve el flujo principal y deja claro qué haría falta para producción.

Gracias. Quedamos atentos a las preguntas."

## 5. Demo local sin backend

### 5.1 Preparación

1. Instalar `Svolt-Asistencia.apk`.
2. Activar modo avión o apagar Wi-Fi y datos.
3. Abrir la app.
4. No configurar ninguna URL en Servidor. La app debe mostrar `sin configurar (modo local)`.

### 5.2 Login con las cuentas locales

1. Mostrar la tarjeta `Cuentas de demostración`.
2. Tocar la cuenta Obrero y mostrar que completa `obrero@smartvolt.cl` y `demo1234`.
3. Tocar Iniciar sesión.
4. Mostrar Inicio con la faena `FAENA-DEMO-01` y el contador de pendientes.

### 5.3 Mostrar la faena

1. Abrir Gestión.
2. Entrar a Faena si la sesión es de administrador, o mostrar la tarjeta de faena en Inicio si es obrero.
3. Mostrar nombre, dirección, centro y radio de 300 metros.
4. Explicar que la faena se sembró en Room y que no se descargó del backend.

### 5.4 Registrar una marca

1. Abrir Asistencia.
2. Dar permisos de ubicación y notificaciones.
3. Tocar Verificar presencia.
4. Mostrar GPS, distancia y baliza.
5. Confirmar que el botón Registrar entrada está habilitado solo si se cumplen las condiciones.
6. Tocar Registrar entrada.
7. Mostrar el mensaje `Marca guardada. Pendiente de sincronizar`.
8. Volver a Inicio y mostrar que el contador de pendientes subió.

Si no hay baliza, el botón queda bloqueado. En ese caso, mostrar la marca pendiente que se registró antes de la exposición y decir que se grabó con la baliza encendida. No inventar una marca en vivo.

### 5.5 Historial

1. Abrir Historial.
2. Mostrar la marca recién creada, con fecha, hora, tipo y estado.
3. Mostrar que el estado es `Pendiente` o `PENDIENTE`.
4. Explicar que el historial lee Room, no la API.

### 5.6 Reporte

1. Cerrar sesión.
2. Entrar como administrador con `joaq.rojasl@duocuc.cl` y `admin1234`.
3. Abrir Gestión, Registro del mes.
4. Mostrar el resumen, el detalle por trabajador y la marca del obrero.
5. Exportar CSV y abrirlo.
6. Exportar PDF y mostrar la tabla y el total.

### 5.7 Horas extra, opcional

1. Entrar como obrero.
2. Abrir Horas extra.
3. Crear una solicitud con fecha, hora de inicio, hora de término y motivo.
4. Mostrar que queda pendiente.
5. Volver al administrador y aprobar o rechazar.
6. Mostrar el estado en la cuenta del obrero.

## 6. Demo opcional con backend de sincronización

### 6.1 Levantar el backend

1. Abrir una terminal en `C:\Users\juako\Desktop\Svolt\Codigo\entrega`.
2. Ejecutar:

```bat
run-backend.bat
```

3. Esperar el mensaje del puerto 8080.
4. En otra terminal, comprobar:

```powershell
Invoke-RestMethod http://localhost:8080/api/health
```

Debe responder `status: ok`.

### 6.2 Conectar el teléfono

Por USB:

```powershell
adb reverse tcp:8080 tcp:8080
```

En la app, abrir Servidor y escribir:

```text
http://127.0.0.1:8080/
```

Por Wi-Fi, usar la IPv4 del PC:

```text
http://192.168.1.36:8080/
```

Tocar Probar. Debe aparecer `Conexión OK`. Tocar Guardar.

### 6.3 Mostrar Swagger

1. Abrir `http://localhost:8080/swagger-ui/index.html`.
2. Mostrar las once rutas, incluidas `/api/usuarios`, `/api/asistencias`, `/api/solicitudes` y `/api/intentos`.
3. Explicar que no hay Authorize porque el backend no pide token.
4. Ejecutar `GET /api/health` desde Swagger.
5. Ejecutar `GET /api/usuarios` y mostrar los tres perfiles demo sin claves. Si el teléfono ya sincronizó, mostrar el cuarto o quinto perfil creado en la app. Ejecutar también `GET /api/intentos`.
6. Ejecutar `GET /api/faenas/FAENA-DEMO-01`.

### 6.4 Pasar una marca a sincronizada

1. Volver a la app con la sesión del obrero.
2. Abrir Inicio y mostrar el contador de pendientes.
3. Tocar `Sincronizar ahora`.
4. Esperar el mensaje de sincronización.
5. Mostrar que la marca pasó de `PENDIENTE` a `SINCRONIZADA` y que `/api/intentos` muestra los intentos fallidos con su motivo.
6. Si se quiere demostrar idempotencia, enviar el mismo lote otra vez desde Swagger y mostrar que no se duplica.

Si la marca no pasa a sincronizada, revisar la URL, el health desde el navegador del teléfono y el firewall. No seguir intentando en vivo más de un minuto.

## 7. Instalación en otro PC y otro teléfono

### 7.1 Diferencia entre APK y backend

- El APK es la app Android. Se instala en el teléfono y funciona sin backend.
- El jar es el backend opcional de sincronización. Se ejecuta en el PC o en un servidor y no reemplaza al APK.
- `run-backend.bat` arranca el jar con Java. No es necesario para la demo local.
- Docker es una alternativa para el backend, no para la app.

### 7.2 Instalación en otro PC

1. Instalar Git.
2. Instalar JDK 17.
3. Instalar Android Studio y el SDK de Android.
4. Clonar el repositorio:

```powershell
git clone https://github.com/JoaquinR0jas/SmartVolt-Asistencia.git
cd SmartVolt-Asistencia
```

5. Crear `local.properties` con la ruta del SDK:

```properties
sdk.dir=C:\\Users\\TU_USUARIO\\AppData\\Local\\Android\\Sdk
```

6. Abrir la carpeta en Android Studio y esperar la sincronización de Gradle.
7. Ejecutar las pruebas de la app:

```powershell
.\gradlew.bat testDebugUnitTest
```

8. Compilar el APK release:

```powershell
.\gradlew.bat assembleRelease -PsmartvoltApiUrl=https://smartvolt-api-joaquin.onrender.com/
```

9. Probar el backend:

```powershell
cd backend
.\gradlew.bat test bootJar
cd ..\entrega
.\run-backend.bat
```

10. Comprobar `http://localhost:8080/api/health` y abrir Swagger.

### 7.3 Instalación en otro teléfono

1. Copiar `Svolt-Asistencia.apk` al teléfono por USB, correo o almacenamiento.
2. Abrir el archivo y permitir la instalación.
3. Abrir la app. No hace falta configurar servidor.
4. Iniciar sesión con una de las tres cuentas locales.
5. Aceptar ubicación y notificaciones.
6. Activar el GPS.
7. Para la baliza, encender un iBeacon o Eddystone en otro teléfono.
8. Abrir Asistencia, verificar y marcar.
9. Revisar Historial, Horas extra y, con el administrador, Registro del mes.
10. Si se quiere sincronizar, conectar el teléfono al backend con `adb reverse` o con la IP del PC y configurar la URL en Servidor.

### 7.4 Las tres cuentas locales

| Rol | Correo | Clave | Nombre |
|---|---|---|---|
| Administrador | joaq.rojasl@duocuc.cl | admin1234 | Joaquin Rojas |
| Capataz | capataz@smartvolt.cl | demo1234 | Julian Silva |
| Obrero | obrero@smartvolt.cl | demo1234 | Valentina Vargas |

Estas cuentas se crean en Room al abrir la app. No dependen del backend. El administrador puede crear otros usuarios y esos también quedan en la base local.

### 7.5 Docker opcional

Si el PC tiene Docker Desktop:

```powershell
cd SmartVolt-Asistencia
docker compose up --build -d
```

Comprobar:

```text
http://localhost:8080/api/health
http://localhost:8080/swagger-ui/index.html
```

Para detenerlo:

```powershell
docker compose down
```

Los archivos `backend/Dockerfile`, `docker-compose.yml` y `render.yaml` están en el repositorio. En este entorno no había Docker instalado, así que el contenedor no se pudo probar. La alternativa sin Docker es `run-backend.bat`.

### 7.6 Problemas frecuentes

- La app no inicia sesión: revisar que se use una de las cuentas locales. El backend no valida el login.
- La sincronización queda pendiente: revisar la URL en Servidor, abrir `/api/health` en el navegador del teléfono y confirmar que el backend esté corriendo.
- `Port 8080 was already in use`: cerrar el proceso que ocupa el puerto o cambiar el puerto al arrancar el jar.
- Docker no está instalado: usar `run-backend.bat`.
- El teléfono no ve el PC por Wi-Fi: usar `adb reverse tcp:8080 tcp:8080` y `http://127.0.0.1:8080/`.
- Android rechaza la instalación por firma distinta: desinstalar la versión anterior y volver a instalar.

## 8. Preguntas probables y respuestas

### 8.1 Sobre el cambio a offline

#### ¿Por qué Room y no solo el backend?

Porque la app tiene que funcionar en terreno, donde la señal no está garantizada. Room es la fuente principal: guarda usuarios, faena, marcas y solicitudes, y permite iniciar sesión, mirar el historial y calcular el reporte sin red. El backend queda como destino de sincronización, no como requisito para usar la app. También evita que una caída de Render o del Wi-Fi deje la demo inutilizable.

#### ¿Por qué WorkManager y no un hilo o un servicio propio?

Porque WorkManager está hecho para trabajo diferido y persistente. Permite exigir red, sobrevive al cierre de la app y reintenta con backoff exponencial. Un hilo dentro de la pantalla se pierde si el usuario sale; un servicio propio obliga a manejar ciclo de vida, reintentos y reinicios. WorkManager ya resuelve eso y es la herramienta recomendada por Android para sincronización en segundo plano.

#### ¿Qué pasa si no hay red?

La app sigue funcionando. La marca se guarda en Room con estado `PENDIENTE` y el historial la muestra de inmediato. WorkManager espera a que haya red y a que el backend esté configurado. Si nunca hay red, la marca no se pierde: queda en el teléfono. El clima sí muestra error, porque depende de Open-Meteo.

#### ¿Cómo se sincroniza exactamente?

WorkManager envía primero los usuarios saneados a `POST /api/sync/usuarios`; ese lote no lleva claves. Después lee lotes de 50 de marcas, intentos y solicitudes y los envía a `POST /api/sync/marcas`, `POST /api/sync/intentos` y `POST /api/sync/solicitudes`. Si el backend responde bien, esas filas pasan a `SINCRONIZADA`. La faena se envía con `PUT /api/sync/faena`. Si falla un lote, se corta el envío, las marcas siguen pendientes y WorkManager reintenta con backoff. La idempotencia por identificador evita duplicados cuando se reenvía un lote.

#### ¿Por qué el backend ya no tiene login?

Porque el login y la administración de cuentas quedaron en el teléfono, y el backend se redujo a sincronización. Mantener dos sistemas de autenticación agregaba complejidad y no aportaba a la demo: la app ya valida el usuario local, el rol y la cuenta activa. El costo es que el backend acepta lotes sin credenciales. Para producción habría que agregar una clave de sincronización o autenticación de servicio.

#### ¿Qué seguridad queda entonces?

En la app: claves con PBKDF2 y sal, cuentas activas o desactivadas, roles, sesión persistida en SharedPreferences y validación de geocerca y baliza en el dispositivo. En el backend: SQL parametrizado, idempotencia y una base SQLite separada. Lo que no hay es autenticación del backend ni validación del trabajador en el servidor. La app confía en el GPS y la baliza del teléfono; la ubicación simulada se detecta y se marca como simulada, pero no se bloquea.

#### ¿Qué pasa con los usuarios y las claves?

Los usuarios viven en Room. Se siembran tres perfiles y la faena `FAENA-DEMO-01`, sin marcas de ejemplo. El administrador puede crear usuarios, desactivarlos y restablecer sus claves localmente. El registro crea un obrero local. La recuperación de clave no envía correo: le dice al usuario que el administrador debe restablecerla. Las claves se guardan con hash y sal, no en texto plano. Al sincronizar, la app envía solo el perfil saneado (id, nombre, correo, rol, faena, capataz, activo y creadoMillis); `claveHash`, `clave` y `pin` nunca salen del teléfono. Si se borran los datos de la app, la semilla vuelve a cargar los tres perfiles.

#### ¿Cuáles son las limitaciones del modo offline?

No hay resolución de conflictos si dos dispositivos editan la misma faena al mismo tiempo. La sincronización necesita que el teléfono alcance la URL del backend. La migración 2 a 3 conserva los datos locales; una base anterior a la versión 2 se recrea y vuelve a cargar la semilla. La recuperación de clave es local y no envía correo. El backend de sincronización no tiene autenticación. Y no se probó en un teléfono físico en esta pasada.

### 8.2 Sobre la app y la operación

#### ¿Cómo funciona la geocerca?

La app calcula la distancia entre la ubicación del teléfono y el centro de la faena con la fórmula de Haversine. Si la distancia es mayor que el radio configurado, el botón de marca se bloquea y se muestra la distancia. El radio se configura en la pantalla Faena y en la semilla es de 300 metros.

#### ¿Cómo funciona la baliza?

La app escanea Bluetooth LE durante unos 12 segundos y acepta iBeacon, Eddystone o el UUID de laboratorio. Si no encuentra una baliza, no habilita la marca. El escaneo se hace en el teléfono, no en el backend.

#### ¿Cómo evitan que alguien marque por otro?

La sesión local identifica al usuario y la app usa su `workerId` al crear la marca. La geocerca y la baliza se validan en el dispositivo. Lo que queda como limitación es que el backend de sincronización no valida identidad: acepta el lote que le envía el teléfono. En producción habría que firmar o autenticar la sincronización y endurecer la detección de ubicación simulada.

#### ¿Qué pasa con la ubicación simulada?

La app la detecta y guarda la marca con la marca de simulada. No la bloquea, para no impedir pruebas en laboratorio. Es una decisión consciente y una limitación de seguridad.

#### ¿Cómo se guarda la sesión?

En SharedPreferences, con el identificador del usuario. No hay token ni validación remota. Al abrir la app, el splash puede restaurar la sesión y entrar directo. Al cerrar sesión, se borra el identificador guardado.

#### ¿Cuántos roles hay?

Cuatro: ADMIN, SUPERVISOR, CAPATAZ y OBRERO. Cada uno tiene pantallas y permisos distintos. El administrador crea y desactiva usuarios y restablece claves locales. El supervisor consulta el panel y el reporte en modo lectura.

#### ¿Cómo crean un usuario?

El administrador entra a Usuarios, elige el rol, escribe nombre, correo y clave, y guarda. Si es obrero, asigna un capataz. El registro público crea un obrero local. Todo queda en Room.

#### ¿Qué API externa usan?

Open-Meteo, para el clima de la faena. Se consulta con Retrofit y se muestra en Inicio. No reemplaza los datos locales y no es necesaria para marcar.

#### ¿Cómo se hace el reporte mensual?

Se calcula desde Room. Suma la asistencia y las horas extra aprobadas, muestra los días, las horas, las solicitudes pendientes y los trabajadores con una entrada sin salida. Las horas de una entrada sin salida no se suman hasta completar la jornada. Se exporta en CSV y PDF.

### 8.3 Sobre pruebas y entrega

#### ¿Qué pruebas tienen?

Veintiséis de app: geocerca, reporte y CSV, semilla local, login local, sesión revalidada contra Room, migración 2 a 3, sincronización pendiente, orden de envío, intentos, permisos Bluetooth, solicitudes ya decididas y DTO seguro de usuario. Treinta de backend: salud, faena, perfiles demo sin claves, sincronización e idempotencia de usuarios, marcas, solicitudes e intentos con nombre y fecha, fechas de Chile, actualización de decisiones, guardado de faena por PUT con versión, errores 400, 404 y 409, límites y migración de usuarios. Total: 56. Todas pasan con `testDebugUnitTest` y `gradlew test`.

#### ¿Por qué no hay una medición de cobertura?

Porque esta versión no tiene un reporte de cobertura fresco y no voy a afirmar un porcentaje sin ese respaldo. La falta de medición queda documentada como limitación. Las 56 pruebas cubren las reglas y la API; falta sumar pruebas instrumentadas de GPS, Bluetooth y UI.

#### ¿Cómo se despliega?

El backend se puede ejecutar con `run-backend.bat` o con Docker. La app se compila en release con la URL del servidor. Para la demo se usa el backend local porque es el que se puede controlar. El despliegue en Render queda para Manual Deploy del usuario. Docker no se probó en este entorno porque no estaba instalado.

#### ¿Se probó en un teléfono físico?

No en esta pasada. El APK está compilado y las pruebas de lógica pasan, pero GPS, Bluetooth y la interfaz se prueban a mano en el dispositivo. Es una limitación que se dice con claridad.

#### ¿Qué hizo cada uno?

Joaquín: backend de sincronización, Swagger, seguridad, despliegue y cierre. Julián: pantallas de la app, navegación, asistencia, demo y guion en vivo. Valentina: datos, Room, semilla, WorkManager, API externa, usuarios, reporte y pruebas.

#### ¿Qué mejorarían primero?

Primero, probar en un teléfono físico y volver a medir la cobertura. Después, agregar autenticación o una clave de sincronización al backend, resolver conflictos entre dispositivos, reemplazar el fallback destructivo de Room para bases anteriores a la versión 2 y agregar correo real para la recuperación de clave. También separar las credenciales de demostración del repositorio.

## 9. Frases que conviene evitar

- "La app es 100 % offline". No es cierto: el clima y la sincronización necesitan red. Lo correcto es "el flujo principal funciona sin backend".
- "Room es solo una caché". No es cierto en esta versión: Room es la fuente principal.
- "El backend valida el login". No es cierto: el backend no tiene login.
- "El backend guarda las claves". No es cierto: solo guarda perfiles saneados; las claves y sus hashes se quedan en el teléfono.
- "El backend tiene tokens". No es cierto: no hay login remoto ni token.
- "Docker está probado". No es cierto: los archivos existen, pero el contenedor no se levantó en este entorno.
- "La cobertura es un porcentaje alto". No hay una medición fresca de esta versión.
- "Funciona en cualquier teléfono". No se probó en un teléfono físico en esta pasada.
- "La sincronización es instantánea". No es cierto: depende de la red, del backend y del ciclo de WorkManager.
- "La marca se pierde si no hay red". Es lo contrario: queda pendiente en Room.
- "La baliza está probada en hardware propio". Solo decirlo si se hizo en el momento.

## 10. Checklist final

- [ ] APK instalado y abierto al menos una vez.
- [ ] Modo avión probado y app abierta sin backend.
- [ ] Las tres cuentas locales probadas.
- [ ] Faena `FAENA-DEMO-01` visible.
- [ ] Permisos de ubicación y notificaciones concedidos.
- [ ] Baliza encendida o plan B preparado.
- [ ] Marca registrada y vista como `PENDIENTE`.
- [ ] Historial y reporte abiertos.
- [ ] Backend opcional probado con `run-backend.bat`.
- [ ] `GET /api/health` responde `ok`.
- [ ] Swagger abierto y once rutas visibles.
- [ ] `GET /api/usuarios` muestra los tres perfiles demo sin claves y, tras sincronizar, cuatro o cinco.
- [ ] `GET /api/intentos` muestra nombre, fecha, motivo y estado.
- [ ] `adb reverse` o IP del PC configurada en Servidor.
- [ ] Marca pasada a `SINCRONIZADA`.
- [ ] Capturas de respaldo en el PDF.
- [ ] Diapositivas o documento abierto.
- [ ] Cronómetro y reparto de tiempos.
- [ ] Cierre con limitaciones y gracias.
