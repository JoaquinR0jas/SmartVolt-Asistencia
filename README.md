# SmartVolt Asistencia

Aplicación Android para registrar y consultar la asistencia del personal en faena. Es un MVP
académico de DSY1105 (Examen de Final de Trayecto) y usa GPS y Bluetooth Low Energy como apoyo para
comprobar la presencia física del trabajador. No es un sistema productivo y no contiene datos
reales de trabajadores.

| Dato | Valor |
|---|---|
| Asignatura | DSY1105 - Desarrollo de Aplicaciones Móviles |
| Evaluación | Examen Final Transversal (EFT) |
| Organización de referencia | Servicio de Ingeniería Smart-Volt SpA |
| Paquete | `cl.smartvolt.asistencia` |
| Plataforma | Android, Kotlin |

## Equipo

| Integrante | Área | Responsabilidad |
|---|---|---|
| Valentina Vargas | A | Interfaz, navegación y pantallas |
| Julián Silva | B | Lógica de negocio, ViewModels, validaciones y almacenamiento |
| Joaquín Rojas | C | Permisos, GPS, Bluetooth BLE y recursos nativos |

## Stack

Kotlin con Jetpack Compose y Material 3, arquitectura MVVM simple, ViewModel con StateFlow,
Navigation Compose, Retrofit + Gson contra un microservicio Spring Boot con SQLite, Room + KSP
como caché local, Open-Meteo como API externa de clima, corrutinas y pruebas con JUnit 4,
MockK, Robolectric y Compose UI Test. La cobertura se mide con JaCoCo sobre la lógica
(`viewmodel/`, `datos/`, `modelo/` y `util/`). El control de versiones está en GitHub.

## Estructura del proyecto

El código está separado en capas simples:

| Carpeta | Contenido |
|---|---|
| `modelo/` | Data classes de dominio, `Clima` y cálculo del reporte mensual |
| `datos/` | `ApiService`, `Repositorio`, `RepositorioRemoto`, `RepositorioConCache`, `AuthRepository`, `ClimaRepositorio` y `Contenedor` |
| `datos/local/` | Entidades, DAOs y `AppDatabase` de Room (`smartvolt_cache.db`) |
| `viewmodel/` | ViewModels de sesión, datos, clima y formularios |
| `ui/view/` | Pantallas de Compose y navegación |
| `ui/components/` | Tarjetas, etiquetas, aviso de caché, errores y mapa reutilizables |
| `ui/theme/` | Colores, tipografía y tema azul |
| `util/` | Sesión, GPS, baliza, permisos, geocerca, fechas, servidor configurable y exportaciones |

La navegación principal tiene cinco rutas de nivel superior: `splash`, `login`, `registro`,
`recuperar` y `principal`. Dentro de `principal` hay cuatro pestañas fijas: Inicio, Asistencia,
Historial y Gestión. Las pantallas `panel`, `faena`, `reporte`, `horas_extra`, `usuarios`,
`cuadrilla` y `perfil` se abren desde las pestañas y no muestran la barra inferior.

## Qué hace la aplicación

La sesión se inicia con una cuenta del backend y el rol decide qué se ve. Hay cuatro perfiles.

El obrero registra entrada y salida, ve el estado de su jornada y su historial, solicita
horas extra indicando fecha, horario y motivo, y puede editar su perfil. Las solicitudes
quedan pendientes hasta que un administrador las revise.

El capataz tiene un panel con la información del equipo: quiénes están presentes, quiénes
ya salieron y cuántas marcas esperan sincronización. Además ve su cuadrilla. No puede aprobar
horas extra ni administrar usuarios.

El supervisor es el cuarto rol. Ve el panel de faena, el registro del mes y la lista de
usuarios en modo lectura. No crea ni desactiva usuarios, no cambia la faena y no aprueba
horas extra.

El administrador crea obreros, capataces y supervisores, desactiva cuentas, cambia la faena y
autoriza o rechaza solicitudes. El rechazo exige un motivo; ese motivo se guarda aparte del
que escribió el trabajador para que la tarjeta no confunda una cosa con la otra. También puede
abrir el registro del mes, cambiar de mes con las flechas y guardar el detalle en CSV o PDF.
El total suma la asistencia y las horas extra aprobadas; las solicitudes pendientes se
informan aparte y no suman horas. Las entradas sin salida quedan marcadas y tampoco se suman.

Además del login, la app permite **crear cuenta** (registro público, siempre OBRERO),
**recuperar la contraseña** (el backend genera una clave temporal que se muestra en pantalla
para la demo) y **editar el perfil** (nombre, correo y clave opcional). Al guardar el perfil se
actualiza `Sesion.usuario` para que el resto de la app use los datos nuevos.

La pantalla de marcación pide ubicación y una baliza BLE cercana antes de habilitar el botón.
Además compara la lectura del GPS con el centro de la faena y no registra si el trabajador
está fuera del radio configurado. Si falta algo, explica qué pasa y no guarda nada. La marca se
envía al microservicio y, cuando queda guardada, la app la muestra como sincronizada. Si falla la
red, la pantalla muestra el error; no hay una cola offline.

## Cuentas y roles

| Rol | Cómo se obtiene | Credenciales |
|---|---|---|
| Administrador | Lo siembra el backend al arrancar | `ADMIN_CORREO` y `ADMIN_CLAVE`; por defecto `joaq.rojasl@duocuc.cl` / `admin1234` |
| Capataz | Lo siembra el backend al arrancar | `capataz@smartvolt.cl` / `demo1234` |
| Obrero | Lo siembra el backend al arrancar | `obrero@smartvolt.cl` / `demo1234` |
| Supervisor | Lo crea un administrador en Usuarios | Correo y clave definidos al crearlo |

Las cuentas de capataz y obrero se crean una sola vez, cuando el backend arranca con
una base nueva. El obrero queda asignado a la cuadrilla del capataz. No se duplican si
el correo ya existe.

El registro público (`POST /api/auth/registro`) siempre crea un OBRERO y devuelve la sesión
iniciada. La recuperación (`POST /api/auth/recuperar`) genera una clave temporal y, si el
correo no existe, responde un mensaje genérico sin revelar la cuenta. El perfil
(`PUT /api/auth/perfil`) permite cambiar nombre, correo y, opcionalmente, la clave.

> **Aviso de demo:** las credenciales del administrador (`joaq.rojasl@duocuc.cl` / `admin1234`)
> son solo para presentar el proyecto. En produccion deben cambiarse con `ADMIN_CORREO` y
> `ADMIN_CLAVE`, y la clave debe rotarse antes de exponer el backend.

## Datos y API

La app usa el microservicio de `backend/`: la faena, las asistencias, las solicitudes de horas
extra y los usuarios viven en SQLite y se consumen con Retrofit. Cada pantalla hace una carga
puntual, muestra un indicador de carga y un mensaje de error con botón de reintento o
actualización. El login, el registro, la recuperación y el perfil pasan por `AuthRepository`.

El rol `SUPERVISOR` puede leer usuarios y cuadrillas, pero no crear, editar ni dar de baja
usuarios. `GET /api/health/db` (con token de ADMIN) permite diagnosticar en Render la ruta de SQLite, si existe la
tabla `usuarios` y cuántas filas tiene, sin exponer claves.

Además, la app mantiene una **caché local con Room** (`smartvolt_cache.db`) de faena,
asistencias, solicitudes y usuarios. Al leer, `RepositorioConCache` intenta el backend, guarda
la copia y devuelve la respuesta; si la red falla, devuelve lo último guardado y la pantalla
muestra el aviso "Mostrando datos guardados". Al escribir, envía al backend y actualiza la
caché. Cada pantalla muestra indicador de carga, error de red con botón de reintento y el aviso
de caché cuando corresponde.

La app también consume la **API externa Open-Meteo** con un cliente Retrofit separado:

```
GET https://api.open-meteo.com/v1/forecast?latitude=...&longitude=...&current=temperature_2m,wind_speed_10m,precipitation&timezone=auto
```

La tarjeta "Clima en la faena" del inicio muestra temperatura, viento y precipitación. Si el
servicio no responde, muestra "No se pudo cargar el clima" sin afectar el resto del inicio.
Esta llamada no pasa por el interceptor del backend, por lo que la URL configurable no la afecta.

La URL base se define con la propiedad Gradle `smartvoltApiUrl` y queda en
`BuildConfig.API_BASE_URL`:

| Uso | Propiedad o URL |
|---|---|
| Emulador Android (por defecto) | `-PsmartvoltApiUrl=http://10.0.2.2:8080/` |
| Teléfono en la misma red | `-PsmartvoltApiUrl=http://IP_DEL_PC:8080/` |
| Producción (release) | `-PsmartvoltApiUrl=https://TU-SERVICIO.onrender.com/` |

El valor por defecto de debug es `http://10.0.2.2:8080/` (10.0.2.2 es el PC visto desde el
emulador). El valor por defecto de release es `https://smartvolt-api.onrender.com/`. Para la
demo, el manifiesto principal permite HTTP, así que el APK firmado también puede apuntar a
`http://IP_DEL_PC:8080/`. En producción se recomienda volver a `usesCleartextTraffic=false` y
usar HTTPS.

### URL del servidor sin recompilar

El login tiene el botón **Servidor**. Ahí se puede escribir la URL, probarla con
`GET /api/health` y guardarla. La URL queda en `SharedPreferences` (`smartvolt_servidor`) y un
interceptor de OkHttp reescribe esquema, host y puerto de las llamadas al backend SmartVolt,
conservando el path y los query params. Sirve para alternar entre:

| Uso | URL |
|---|---|
| Emulador | `10.0.2.2:8080` |
| Teléfono en la misma red | `IP_DEL_PC:8080` |
| Producción | `https://smartvolt-api-joaquin.onrender.com/` |

Si no se guarda ninguna URL se usa `BuildConfig.API_BASE_URL`. Open-Meteo no pasa por ese
interceptor.

Las cuentas son ficticias. La autenticación de demostración no representa un sistema real y
no se deben cargar datos personales, credenciales ni llaves privadas.

## Exportación del registro

El administrador puede guardar el mes en dos formatos, ambos con el selector de archivos de
Android y sin permisos de almacenamiento:

- CSV con nombre `registro-smartvolt-AAAA-MM.csv`, en UTF-8 con BOM, separador punto y coma
  y coma decimal. Tiene una fila por trabajador y día, con 9 columnas que incluyen horas de
  asistencia, horas extra y horas totales. La última fila es el total del mes.
- PDF con nombre `registro-smartvolt-AAAA-MM.pdf`, en hoja A4 vertical. Lleva el resumen del
  mes, la tabla por trabajador y día, y el total. Si la tabla no cabe, agrega páginas con el
  encabezado repetido y el número de página al pie.

## Cómo ejecutar

1. Clonar el repositorio y abrirlo en Android Studio.
2. Esperar la sincronización de Gradle y aceptar el SDK que pida.
3. Levantar el backend local (ver sección Backend) en `http://localhost:8080`.
4. Elegir la configuración `app` y un emulador o teléfono conectado.
5. Ejecutar con el botón Run. En el emulador la app usa `http://10.0.2.2:8080/`.

Desde PowerShell:

```powershell
.\gradlew.bat testDebugUnitTest                                  # 12 pruebas de app
.\gradlew.bat assembleDebug                                      # APK debug
.\gradlew.bat assembleRelease                                    # APK release firmado
.\gradlew.bat jacocoTestReport                                   # cobertura HTML/XML
.\gradlew.bat testDebugUnitTest assembleRelease --no-configuration-cache --console=plain
```

La cobertura queda en `app/build/reports/jacoco/jacocoTestReport/html/index.html`. Se mide solo
la lógica (`viewmodel/`, `datos/`, `modelo/`, `util/`); se excluyen `ui/`, `MainActivity`,
`AppNavHost`, `BuildConfig`, `R`, clases generadas por Room/KSP y `ReportePdf`, que depende de
`PdfDocument` nativo y no corre en JVM. Resultado de la última corrida: 7,01 % de líneas y 4,49 %
de ramas. El conjunto se redujo a 20 pruebas (12 de app y 8 de backend) por decisión de alcance,
así que la cobertura ya no alcanza el 80 % que pide el EFT.

Para apuntar a un teléfono físico o a producción:

```powershell
.\gradlew.bat assembleDebug -PsmartvoltApiUrl=http://192.168.1.36:8080/
.\gradlew.bat assembleRelease -PsmartvoltApiUrl=https://mi-servicio.onrender.com/
```

### Ejecución desde la entrega

La carpeta `entrega/` trae lo necesario para probar sin compilar:

- `SmartVolt-Asistencia.apk`, el APK release firmado.
- `smartvolt-api.jar`, el backend con Swagger.
- `run-backend.bat`, que arranca el backend en Windows con Java 17.
- `keystore.properties` y `smartvolt-release.jks`, para recompilar el release.
- `README-EJECUCION.md`, con los pasos para otro PC y otro teléfono.

Desde PowerShell:

```powershell
cd entrega
.\run-backend.bat
```

En otra terminal, comprobar `http://localhost:8080/api/health` y abrir
`http://localhost:8080/swagger-ui.html`. En el teléfono, instalar el APK, tocar la fila del
servidor y usar `http://IP_DEL_PC:8080/`. El emulador usa `http://10.0.2.2:8080/`. La guía
completa está en [entrega/README-EJECUCION.md](entrega/README-EJECUCION.md).

### Firma release

El keystore de la entrega está en `app/smartvolt-release.jks`, se versiona en Git junto con
`keystore.properties` y usa:

| Dato | Valor |
|---|---|
| Alias | `smartvolt` |
| Claves | En `keystore.properties`, que no se publica fuera de la entrega |

`keystore.properties.example` queda como plantilla. El APK firmado se genera con
`assembleRelease` y se copia a `C:\Users\juako\Desktop\SmartVolt-Asistencia.apk` y a
`entrega/SmartVolt-Asistencia.apk`. El build de entrega se hizo con:

```powershell
.\gradlew.bat testDebugUnitTest assembleRelease `
  -PsmartvoltApiUrl=https://smartvolt-api-joaquin.onrender.com/ `
  --no-configuration-cache --console=plain
```

## Limitaciones

GPS y BLE se probaron en emulador con datos simulados. La lectura de una baliza real exige un
teléfono físico y una baliza autorizada, así que la matriz de pruebas de campo sigue
pendiente. La ubicación simulada se advierte, pero no bloquea el registro, y no hay cola de
revisión.

El backend REST está en `backend/` y la app Android lo consume con Retrofit. Para probar sin
el backend levantado, las pantallas usan la caché Room y muestran "Mostrando datos guardados";
si nunca se cargaron datos, aparece el error de red con el botón de reintento. La caché es de
solo lectura cuando no hay red: las escrituras nuevas necesitan conexión.

La recuperación de contraseña devuelve la clave temporal en la respuesta para que la demo se
pueda completar sin correo real. En un sistema productivo esa clave no debería mostrarse en la
pantalla ni viajar en la respuesta.

## Backend

El microservicio está en `backend/`: Spring Boot 3.5.7, Java 17, JdbcTemplate y SQLite,
dockerizado con un volumen persistente en `/data`. Expone la API descrita en
[docs/api-rest.md](docs/api-rest.md) y se levanta con `docker compose up --build`.

### Swagger UI

Con el backend levantado, la documentacion interactiva queda disponible sin token en:

| Recurso | URL |
|---|---|
| Swagger UI | `http://localhost:8080/swagger-ui.html` |
| Swagger UI alternativo | `http://localhost:8080/swagger-ui/index.html` |
| OpenAPI JSON | `http://localhost:8080/v3/api-docs` |
| OpenAPI YAML | `http://localhost:8080/v3/api-docs.yaml` |

Para probar rutas protegidas, haga `POST /api/auth/login`, copie el token y use el boton
**Authorize** de Swagger. Ver la documentacion no exige token; las operaciones protegidas
responden 401 si se ejecutan sin el.

```powershell
cd backend
$env:JAVA_HOME = "C:\Users\juako\.jdks\jdk-17.0.20.1+1"
.\gradlew.bat test
.\gradlew.bat bootRun       # http://localhost:8080
# Al arrancar se crean la faena y el administrador. No hay endpoint de datos de demostración.
```

Para el emulador se usa `http://10.0.2.2:8080/`; para un teléfono, la IP del PC en la misma
red. Al publicar en Render o Railway se usa esa URL HTTPS en release con
`-PsmartvoltApiUrl=https://.../`. Las instrucciones completas, variables de entorno y ejemplos
curl están en [backend/README.md](backend/README.md).

## Documentación

- [docs/pruebas-area-c.md](docs/pruebas-area-c.md): pruebas de campo, contratos de ubicación
  y BLE, umbrales y casos PT.
- [docs/faena-configuracion.md](docs/faena-configuracion.md): campos de la faena, cálculo del
  radio y alcance.
- [docs/registro-mensual.md](docs/registro-mensual.md): cálculo de horas, formato del CSV y
  estructura del PDF.
- [docs/DISENO_VISUAL_SMARTVOLT.md](docs/DISENO_VISUAL_SMARTVOLT.md): paleta, tipografía y
  criterios visuales.
- [docs/api-rest.md](docs/api-rest.md): contrato de endpoints, roles, API externa, caché Room,
  URL configurable y comandos de compilación.
- [backend/README.md](backend/README.md): comandos, Docker y despliegue del microservicio.

