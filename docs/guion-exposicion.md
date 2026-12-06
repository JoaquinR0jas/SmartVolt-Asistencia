# Guion de exposición SmartVolt

## 1. Ficha de la presentación

- Asignatura: DSY1105, Desarrollo de Aplicaciones Móviles.
- Proyecto: SmartVolt, control de asistencia en faena.
- Integrantes: Joaquin Rojas, Julian y Valentina.
- Duración: 15 minutos de exposición y 5 minutos de preguntas.
- Formato: demo en vivo con el teléfono y el backend local; Swagger abierto en el PC.
- Respaldo: APK instalado, backend local levantado y capturas en el PDF de la guía.

SmartVolt es una app Android para registrar la entrada y la salida de trabajadores en una faena. El teléfono pide ubicación y una baliza Bluetooth cercana, valida que el trabajador esté dentro del radio configurado y envía la marca a un microservicio Spring Boot con base SQLite. El administrador crea usuarios, el capataz revisa su cuadrilla y el supervisor consulta el panel y el registro mensual. La app también muestra el clima de la faena con Open-Meteo y guarda una copia local en Room para consultar datos cuando la red falla.

El estado real del proyecto para la defensa:

- 20 pruebas automatizadas: 12 de app y 8 de backend, todas en verde.
- Cobertura actual: 7,01 % de líneas y 4,49 % de ramas.
- El conjunto se redujo por decisión de tiempo. La cobertura no alcanza el 80 % que pide el EFT y hay que decirlo con claridad si el profesor pregunta.
- El APK está firmado con el keystore del repositorio y el backend se puede levantar en el PC.
- Render puede responder 500. El plan principal de la demo es el backend local; Render queda como respaldo.

## 2. Antes de presentar

### 2.1 Revisión del PC

1. Encender el PC y conectarlo a la misma red Wi-Fi que el teléfono.
2. Abrir una terminal en la carpeta del proyecto.
3. Verificar que Java 17 esté disponible:

```powershell
java -version
```

Debe mostrar una versión 17. Si no aparece, usar:

```powershell
$env:JAVA_HOME = "C:\Users\juako\.jdks\jdk-17.0.20.1+1"
```

4. Levantar el backend local en el puerto 8080:

```powershell
cd C:\Users\juako\Desktop\SmartVolt-Render\backend
.\gradlew.bat bootRun
```

La terminal debe mostrar `Tomcat started on port 8080` y la creación de la faena y el administrador. No cerrar esa ventana durante la exposición.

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
adb install -r "C:\Users\juako\Desktop\SmartVolt-Asistencia.apk"
```

9. Abrir la app una vez y dejarla en la pantalla de login. Así se comprueba que arranca y que no hay un error de instalación.

### 2.2 Revisión del teléfono

1. Instalar el APK desde el escritorio o desde `EXAMEN APP\Entrega\SmartVolt-Asistencia.apk`.
2. Aceptar la instalación de aplicaciones de origen desconocido si Android la pide.
3. Conectar el teléfono a la misma Wi-Fi del PC.
4. Abrir la app y entrar al diálogo Servidor del login.
5. Escribir la URL del backend local:

```text
http://IP_DEL_PC:8080/
```

Por ejemplo:

```text
http://192.168.1.36:8080/
```

6. Tocar Probar y esperar la respuesta correcta. Si falla, revisar el firewall de Windows y que el teléfono esté en la misma red.
7. Dar permiso de ubicación y de notificaciones.
8. Activar el GPS del teléfono.
9. Si se va a mostrar la baliza, preparar un segundo teléfono con nRF Connect o Locate Beacon y encender un iBeacon o un Eddystone. La app acepta cualquier iBeacon o el UUID de laboratorio configurado.
10. Si no hay baliza física, mostrar el bloqueo de la marca y explicar que el botón se habilita solo cuando la baliza aparece. No inventar una marca.

### 2.3 Revisión de Swagger

1. Abrir `http://localhost:8080/swagger-ui/index.html`.
2. Verificar que aparezcan los grupos de autenticación, usuarios, faenas, asistencias, solicitudes y salud.
3. Probar el login desde Swagger:

```json
{
  "correo": "joaq.rojasl@duocuc.cl",
  "clave": "admin1234"
}
```

4. Copiar el token de la respuesta.
5. Tocar Authorize, pegar el token y confirmar.
6. Probar un endpoint protegido, por ejemplo `GET /api/usuarios`.
7. Si el backend local no responde, usar el plan B y no perder tiempo en vivo.

### 2.4 Plan B

- Si Render responde 500, usar el backend local. Es el plan principal de la presentación.
- Si el teléfono no conecta a la IP del PC, usar el emulador con `http://10.0.2.2:8080/`.
- Si no hay baliza, mostrar la pantalla de Asistencia con el aviso de baliza no encontrada y explicar la regla.
- Si no hay internet, mostrar el clima con error y explicar que la app sigue funcionando con la caché local.
- Si el proyector falla, usar el PDF de la guía y las capturas de la entrega.
- Si el backend no arranca, usar `Entrega\run-backend.bat` o el jar `smartvolt-api.jar`.

## 3. Reparto y tiempos

| Minuto | Quién | Tema |
|---|---|---|
| 0:00 a 1:30 | Joaquin | Apertura, problema y objetivo |
| 1:30 a 3:30 | Julian | App, pantallas y recorrido del trabajador |
| 3:30 a 5:30 | Valentina | Roles, datos, Room y API externa |
| 5:30 a 8:30 | Julian | Demo de asistencia, geocerca y baliza |
| 8:30 a 11:00 | Joaquin | Backend, Swagger, seguridad y despliegue |
| 11:00 a 13:00 | Valentina | Registro mensual, CSV, PDF y pruebas |
| 13:00 a 15:00 | Joaquin | Limitaciones, aprendizajes y cierre |

La idea es que los tres hablen, que la demo ocurra en el medio y que el cierre no se coma las preguntas.

## 4. Guion palabra por palabra

### 4.1 Apertura, Joaquin, 0:00 a 1:30

"Buenos días. Somos Joaquin, Julian y Valentina, y presentamos SmartVolt, una aplicación Android para controlar la asistencia de trabajadores en una faena.

El problema que elegimos es simple: en una obra o faena la asistencia se anota en papel, en planillas o en un grupo de mensajes. Eso permite errores, marcas duplicadas y discusiones sobre quién llegó y a qué hora. Nuestra solución registra la entrada y la salida desde el teléfono, con ubicación GPS y una baliza Bluetooth cerca del punto de marcaje. La marca solo se guarda si el trabajador está dentro del radio de la faena y si la baliza está presente.

La app tiene cuatro roles: administrador, supervisor, capataz y obrero. El administrador crea usuarios y revisa el registro mensual; el capataz ve su cuadrilla; el supervisor consulta el panel; el obrero marca su asistencia y solicita horas extra. El backend está hecho en Spring Boot con SQLite, la app usa Retrofit y Room como caché, y el clima se obtiene de Open-Meteo."

### 4.2 App y recorrido, Julian, 1:30 a 3:30

"La app tiene un arranque con splash, un login real contra el backend y un contenedor principal con cuatro pestañas: Inicio, Asistencia, Historial y Gestión.

En Inicio el trabajador ve su jornada de hoy, la faena actual, la entrada, la salida y el estado de sincronización. En Asistencia se piden los permisos, se lee el GPS, se busca la baliza y se muestra la distancia al centro de la faena. Si el trabajador está fuera del radio, el botón queda bloqueado y aparece un mensaje con los metros de distancia. En Historial se ven las marcas, con filtros por entrada y salida. En Gestión cada rol ve sus tarjetas: el obrero ve Horas extra; el capataz ve Panel y Mi cuadrilla; el administrador ve Panel, Faena, Usuarios, Registro del mes y Horas extra; el supervisor ve Panel, Registro, Usuarios en modo lectura y Mi perfil.

El diseño es azul y blanco, con tarjetas, estados y mensajes claros. No usamos una librería de mapas pesada: mostramos un mapa estático de Mapbox con la ubicación. La app funciona en un teléfono Android desde la versión 7.0."

### 4.3 Roles, datos y API externa, Valentina, 3:30 a 5:30

"La información vive en dos lugares. La fuente de verdad es el backend Spring Boot con SQLite. La app guarda una copia en Room para poder mostrar datos cuando la red falla; esa caché se llama `smartvolt_cache.db` y no reemplaza al servidor.

El modelo principal tiene usuarios, faenas, asistencias y solicitudes de horas extra. Los usuarios tienen rol, faena y, en el caso del obrero, un capataz asignado. El administrador crea capataces y obreros; el registro público crea siempre un obrero. El login devuelve un token que la app envía en el encabezado Authorization. El perfil se puede editar y la contraseña se puede recuperar con una clave temporal para la demo.

La API externa es Open-Meteo. La consultamos con Retrofit y mostramos el clima de la faena en Inicio. Si Open-Meteo falla, la app no se cae: muestra el error y sigue con los datos del backend y la caché. Esto cumple el requisito de una API pública externa sin mezclarla con los datos propios."

### 4.4 Demo de asistencia, Julian, 5:30 a 8:30

"Ahora muestro el flujo principal. Estoy en el teléfono con la sesión del obrero.

Primero abro Asistencia. La app pide permiso de ubicación y de notificaciones. Toco Verificar presencia. La pantalla muestra la precisión del GPS, la distancia al centro de la faena y el estado de la baliza. Si la baliza no aparece, el botón de registrar entrada queda deshabilitado. Esto es intencional: no queremos que una marca se guarde solo porque el GPS dijo que sí.

Cuando la ubicación está dentro del radio y la baliza aparece, se habilita Registrar entrada. Al tocar, la app envía la marca al backend y la guarda en la caché local. La tarjeta cambia a entrada registrada y el historial se actualiza. Para la salida se hace el mismo control; no se puede registrar una salida sin una entrada abierta.

Luego abro Historial y muestro las marcas del trabajador. Después abro Horas extra y creo una solicitud con fecha, hora de inicio, hora de término y motivo. La solicitud queda pendiente. En el teléfono del administrador se aprueba o se rechaza; el rechazo exige un motivo.

Si el profesor pide ver el bloqueo, me muevo fuera del radio o apago la baliza. La app muestra el mensaje y no guarda nada. Esa es la diferencia con una app que solo advierte: aquí la geocerca y la baliza son condiciones, no decoración."

### 4.5 Backend, Swagger y seguridad, Joaquin, 8:30 a 11:00

"El backend es un microservicio Spring Boot 3.5.7 con Java 17, JdbcTemplate y SQLite. Corre en el puerto 8080 y expone salud, autenticación, usuarios, faenas, asistencias y solicitudes.

La autenticación usa un token Bearer. El login devuelve el token y los datos del usuario. Los endpoints de usuarios y de asistencia revisan el rol: el administrador puede crear y desactivar usuarios; el capataz solo ve su cuadrilla; el obrero solo ve y crea sus propias marcas; el supervisor consulta en modo lectura. Las rutas de Swagger y la documentación quedan públicas, pero las operaciones protegidas piden el token.

Swagger está disponible en `http://localhost:8080/swagger-ui/index.html` y el contrato JSON en `http://localhost:8080/v3/api-docs`. Desde Swagger se puede iniciar sesión, copiar el token, usar Authorize y probar los endpoints. En Render la misma ruta es `https://smartvolt-api-joaquin.onrender.com/swagger-ui/index.html`, aunque el servicio gratuito puede dormir o responder 500; por eso la demo principal es local.

La base se crea al arrancar. La faena por defecto es Faena Andes y el administrador inicial se define con las variables ADMIN_NOMBRE, ADMIN_CORREO y ADMIN_CLAVE. Para la entrega están los valores de demo, y eso queda documentado como una limitación de seguridad: en producción no se versionan credenciales ni el keystore.

Las decisiones de seguridad que tomamos: las asistencias y las solicitudes piden token; el workerId y el siteId salen del token, no del cuerpo; el último administrador no se puede desactivar; un usuario inactivo recibe 401; la recuperación no enumera correos; y la decisión de una solicitud es atómica. Lo que queda pendiente: no hay rate limit, la sesión del backend es en memoria, la app confía en el GPS y la baliza del teléfono, y Render usa una base efímera en /tmp."

### 4.6 Registro mensual, CSV, PDF y pruebas, Valentina, 11:00 a 13:00

"El administrador abre Gestión y entra a Registro del mes. El selector permite moverse entre meses, sin meses futuros. El reporte suma la asistencia y las horas extra aprobadas, muestra los días, las horas, las solicitudes pendientes y los trabajadores con una entrada sin salida. Las horas de una entrada sin salida no se suman hasta completar la jornada.

El reporte se puede exportar en CSV y en PDF. El CSV usa punto y coma, coma decimal, BOM para Excel y una fila de totales. El PDF es A4, con encabezado, resumen, tabla por trabajador y por día, totales y número de página. La app usa el selector de archivos de Android, así que no pide permisos de almacenamiento.

Sobre las pruebas: quedaron 20. Doce son de la app, cinco de la geocerca y siete del cálculo del reporte. Ocho son del backend: faena, asistencia, solicitudes, autorización y errores. Todas pasan. La cobertura actual es 7,01 % de líneas y 4,49 % de ramas. La redujimos por tiempo y no alcanza el 80 % que pide el EFT; es una limitación que asumimos y que está documentada. Lo que sí está probado es la geocerca, el cálculo mensual y los endpoints principales."

### 4.7 Limitaciones y cierre, Joaquin, 13:00 a 15:00

"Para cerrar, lo que funciona hoy: login real, cuatro roles, creación de usuarios, cuadrilla, asistencia con GPS, geocerca y baliza, horas extra, reporte, CSV, PDF, clima, caché y Swagger.

Lo que falta o está limitado: la cobertura no llega al 80 %; la app no tiene una cola offline, así que una marca sin red no se guarda para después; el servidor confía en la hora y la ubicación que envía el teléfono; la recuperación entrega una clave temporal para la demo; Render puede fallar y la base es efímera; y la baliza se probó con el escaneo, pero no con hardware propio en todos los casos.

Lo que aprendimos: separar la app del backend, usar un token en cada llamada, tratar la geocerca como una regla y no como un aviso, y documentar lo que no está terminado. SmartVolt no es un producto comercial; es una demo académica que resuelve el flujo principal y deja claro qué haría falta para producción.

Gracias. Quedamos atentos a las preguntas."

## 5. Demo paso a paso

### 5.1 Login del administrador

1. Abrir la app.
2. En el diálogo Servidor, escribir `http://IP_DEL_PC:8080/`.
3. Tocar Probar.
4. Ingresar con `joaq.rojasl@duocuc.cl` y `admin1234`.
5. Mostrar Inicio: saludo, faena, jornada y clima.
6. Abrir Gestión y mostrar las tarjetas de administrador.

### 5.2 Crear un capataz

1. En Gestión, tocar Usuarios.
2. Tocar Crear usuario.
3. Elegir rol Capataz.
4. Escribir nombre, correo y clave.
5. Guardar.
6. Mostrar la lista y el rol.

### 5.3 Crear un obrero y asignarlo

1. Crear otro usuario con rol Obrero.
2. Elegir el capataz creado.
3. Guardar.
4. Mostrar que el obrero aparece con su capataz.

### 5.4 Entrar como capataz

1. Cerrar sesión.
2. Iniciar sesión con el capataz.
3. Abrir Mi cuadrilla.
4. Mostrar el obrero asignado y su última marca.

### 5.5 Entrar como obrero y marcar

1. Cerrar sesión e iniciar como obrero.
2. Abrir Asistencia.
3. Dar permisos.
4. Tocar Verificar presencia.
5. Mostrar GPS, distancia y baliza.
6. Si está dentro y hay baliza, tocar Registrar entrada.
7. Mostrar la confirmación y el Historial.
8. Repetir para la salida.

### 5.6 Horas extra

1. Abrir Horas extra.
2. Elegir fecha, hora de inicio, hora de término y motivo.
3. Enviar la solicitud.
4. Volver al administrador.
5. Aprobar o rechazar la solicitud.
6. Mostrar el estado en el obrero.

### 5.7 Reporte y exportación

1. Entrar como administrador.
2. Abrir Gestión, Registro del mes.
3. Mostrar el resumen y el detalle.
4. Exportar CSV.
5. Abrir el CSV en Excel o en el visor.
6. Exportar PDF.
7. Abrir el PDF y mostrar la tabla y el total.

### 5.8 Swagger

1. Abrir `http://localhost:8080/swagger-ui/index.html`.
2. Mostrar los grupos de endpoints.
3. Probar el login.
4. Copiar el token.
5. Usar Authorize.
6. Ejecutar `GET /api/usuarios`.
7. Mostrar la respuesta.

## 6. Instalación en un PC nuevo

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
7. Levantar el backend:

```powershell
cd backend
$env:JAVA_HOME = "C:\ruta\al\jdk-17"
.\gradlew.bat bootRun
```

8. Compilar el APK:

```powershell
cd ..
.\gradlew.bat assembleRelease -PsmartvoltApiUrl=https://smartvolt-api-joaquin.onrender.com/
```

9. Instalar en el teléfono:

```powershell
adb install -r app\build\outputs\apk\release\app-release.apk
```

10. Probar el backend con `Invoke-RestMethod http://localhost:8080/api/health` y abrir Swagger.

## 7. Instalación y uso en el teléfono

1. Copiar el APK al teléfono por USB, correo o almacenamiento.
2. Abrir el archivo y permitir la instalación.
3. Conectar el teléfono a la misma Wi-Fi del PC.
4. Abrir la app y tocar el engranaje o el texto Servidor en el login.
5. Escribir `http://IP_DEL_PC:8080/` y tocar Probar.
6. Iniciar sesión con el usuario de demo.
7. Aceptar ubicación y notificaciones.
8. Activar el GPS.
9. Para la baliza, encender un iBeacon o Eddystone en otro teléfono.
10. Abrir Asistencia, verificar y marcar.
11. Revisar Historial, Horas extra y, con el administrador, Registro del mes.
12. Para la caché, apagar la Wi-Fi y volver a abrir una pantalla ya cargada. La app muestra el aviso de datos guardados; no se pueden crear marcas nuevas sin red.

## 8. Preguntas probables y respuestas

### ¿Por qué usaron Spring Boot y no solo Room?

Porque el EFT pide un microservicio propio con base de datos. Room queda como caché local para consultar datos cuando la red falla. La fuente de verdad es el backend.

### ¿Cómo funciona la geocerca?

La app calcula la distancia entre la ubicación del teléfono y el centro de la faena con la fórmula de Haversine. Si la distancia es mayor que el radio configurado, el botón de marca se bloquea y se muestra la distancia. El radio se configura en la pantalla Faena.

### ¿Cómo evitan que alguien marque por otro?

Hoy el backend toma el workerId del token, así que un obrero no puede crear una marca a nombre de otro. La app confía en el GPS y la baliza del teléfono, y eso queda como limitación: un dispositivo con permisos de root o una ubicación simulada podría engañar al cliente.

### ¿Cómo se guarda la sesión?

El token se guarda en memoria durante la sesión. Si se cierra la app, hay que volver a iniciar sesión. Es una limitación conocida y una mejora para producción sería usar un almacenamiento seguro.

### ¿Qué pasa si el backend está caído?

La app muestra el error y, si ya había datos en la caché, permite consultarlos. No hay una cola offline: una marca nueva no se guarda para enviarla después.

### ¿Por qué la cobertura no llega al 80 %?

Porque redujimos el conjunto a 20 pruebas por tiempo. Las pruebas que quedaron cubren la geocerca, el cálculo del reporte y los endpoints principales. La cobertura es 7,01 % de líneas y 4,49 % de ramas, y está documentada como una brecha frente al EFT.

### ¿Qué pruebas tienen?

Doce de app: cinco de geocerca y siete del reporte mensual. Ocho de backend: faena, asistencia, solicitudes, autorización y errores. Todas pasan con `testDebugUnitTest` y `gradlew test`.

### ¿Cómo se despliega?

El backend se puede desplegar en Render o Railway con Docker. La app se compila en release con la URL del servidor. Para la demo usamos el backend local porque Render free duerme y puede responder 500.

### ¿Qué API externa usan?

Open-Meteo, para el clima de la faena. Se consulta con Retrofit y se muestra en Inicio. No reemplaza los datos del backend.

### ¿Cuántos roles hay?

Cuatro: administrador, supervisor, capataz y obrero. Cada uno tiene pantallas y permisos distintos.

### ¿Cómo crean un usuario?

El administrador entra a Usuarios, elige el rol, escribe nombre, correo y clave, y guarda. Si es obrero, asigna un capataz. El registro público crea un obrero.

### ¿Cómo funciona la baliza?

La app escanea Bluetooth LE y acepta iBeacon, Eddystone o el UUID de laboratorio. Si no encuentra una baliza, no habilita la marca. El escaneo dura unos 12 segundos.

### ¿Por qué no hay una cola offline?

Porque el alcance de la demo prioriza la validación en línea y la simplicidad. Una cola offline requiere resolver conflictos, duplicados y sincronización, y no alcanzamos a implementarla con pruebas.

### ¿Qué mejorarían primero?

Primero, subir la cobertura y agregar pruebas de autenticación, roles y caché. Después, una cola offline, sesión persistente, rate limit, y separar las credenciales de demo del repositorio.

### ¿Qué hizo cada uno?

Joaquin: backend, autenticación, Swagger, seguridad y despliegue. Julian: pantallas de la app, navegación, asistencia y demo. Valentina: datos, Room, API externa, usuarios, reporte y pruebas.

## 9. Frases que conviene evitar

- "Está terminado al 100 %". No es cierto: hay limitaciones documentadas.
- "La cobertura es 80 %". No es cierto en esta versión.
- "Render siempre funciona". No es cierto; el plan A es local.
- "La app valida el GPS en el servidor". No es cierto; el servidor confía en el cliente.
- "La baliza está probada en hardware". Solo si se hizo en el momento; si no, decirlo.

## 10. Checklist final

- [ ] Backend local levantado en 8080.
- [ ] Swagger abierto y login probado.
- [ ] APK instalado en el teléfono.
- [ ] Teléfono en la misma Wi-Fi.
- [ ] URL del servidor configurada.
- [ ] Permisos de ubicación y notificaciones.
- [ ] Usuario administrador disponible.
- [ ] Capataz y obrero creados.
- [ ] Baliza encendida o excusa preparada.
- [ ] PDF de la guía y capturas de respaldo.
- [ ] Diapositivas o documento abierto.
- [ ] Cronómetro y reparto de tiempos.
- [ ] Cierre con limitaciones y gracias.
