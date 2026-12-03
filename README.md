# SmartVolt Asistencia

Aplicación Android para registrar y consultar la asistencia del personal en faena. Es un MVP
académico de DSY1105 (Evaluación Parcial 2) y usa GPS y Bluetooth Low Energy como apoyo para
comprobar la presencia física del trabajador. No es un sistema productivo y no contiene datos
reales de trabajadores.

| Dato | Valor |
|---|---|
| Asignatura | DSY1105 - Desarrollo de Aplicaciones Móviles |
| Evaluación | Evaluación Parcial 2 (EP2) |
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
Navigation Compose, Retrofit + Gson contra un microservicio Spring Boot con SQLite, corrutinas
y pruebas con JUnit 4, MockK, Robolectric y Compose UI Test. La cobertura se mide con JaCoCo.
El control de versiones está en GitHub y la planificación de tareas en Trello.

## Estructura del proyecto

El código está separado en capas simples:

| Carpeta | Contenido |
|---|---|
| `modelo/` | Data classes de dominio, cuentas demo y cálculo del reporte mensual |
| `datos/` | `ApiService`, `Repositorio`, `RepositorioRemoto`, `Contenedor` y `AuthRepository` |
| `viewmodel/` | ViewModels que cargan datos con el repositorio y manejan carga/error |
| `ui/view/` | Pantallas de Compose y navegación |
| `ui/components/` | Tarjetas, etiquetas, errores y mapa reutilizables |
| `ui/theme/` | Colores, tipografía y tema azul |
| `util/` | Sesión, GPS, baliza, permisos, geocerca, fechas y exportaciones |

La navegación principal tiene tres rutas: `splash`, `login` y `principal`. Dentro de
`principal` hay cuatro pestañas fijas: Inicio, Asistencia, Historial y Gestión. Las pantallas
`panel`, `faena`, `reporte` y `horas_extra` se abren desde las pestañas y no muestran la barra
inferior.

## Qué hace la aplicación

La sesión se inicia con una cuenta del backend y el rol decide qué se ve. Hay cuatro perfiles.

El obrero registra entrada y salida, ve el estado de su jornada y su historial, y solicita
horas extra indicando fecha, horario y motivo. Las solicitudes quedan pendientes hasta que un
administrador las revise.

El capataz tiene un panel con la información del equipo: quiénes están presentes, quiénes
ya salieron y cuántas marcas esperan sincronización. No puede aprobar horas extra.

El supervisor ve el panel, el registro del mes y la lista de usuarios en modo lectura. No
crea ni edita usuarios, no cambia la faena y no aprueba horas extra.

El administrador además autoriza o rechaza las solicitudes. El rechazo exige un motivo.
Ese motivo se guarda aparte del que escribió el trabajador, para que la tarjeta no confunda
una cosa con la otra.

Solo el administrador puede cambiar el lugar de la faena: nombre, dirección, coordenadas del
centro y radio de marcación. El resto de las cuentas ve ese nombre en el inicio, el historial
y el panel.

Ese mismo rol puede abrir el registro del mes, cambiar de mes con las flechas y guardar el
detalle en un CSV o en un PDF. El total suma la asistencia y las horas extra aprobadas; las
solicitudes pendientes se informan aparte y no suman horas. Las entradas sin salida quedan
marcadas y tampoco se suman. El registro es solo de horas.

La pantalla de marcación pide ubicación y una baliza BLE cercana antes de habilitar el botón.
Además compara la lectura del GPS con el centro de la faena y no registra si el trabajador
está fuera del radio configurado. Si falta algo, explica qué pasa y no guarda nada. Cada marca
se envía al microservicio con estado pendiente de sincronización y la interfaz lo indica.

## Cuentas y roles

| Rol | Cómo se obtiene | Credenciales |
|---|---|---|
| Administrador | Lo siembra el backend al arrancar | `ADMIN_CORREO` y `ADMIN_CLAVE`; por defecto `joaq.rojasl@duocuc.cl` / `admin1234` |
| Supervisor | Lo crea un administrador en Usuarios | Correo y clave definidos al crearlo |
| Capataz | Lo crea un administrador en Usuarios | Correo y clave definidos al crearlo |
| Obrero | Registro público en la app o creación por un administrador | Las que elige al registrarse |

El registro público (`POST /api/auth/registro`) siempre crea un OBRERO y devuelve la sesión
iniciada. La recuperación (`POST /api/auth/recuperar`) genera una clave temporal y, si el
correo no existe, responde un mensaje genérico sin revelar la cuenta. El perfil
(`PUT /api/auth/perfil`) permite cambiar nombre, correo y, opcionalmente, la clave.

## Datos y API

La app usa el microservicio de `backend/`: la faena, las asistencias, las solicitudes de horas
extra y los usuarios viven en SQLite y se consumen con Retrofit. Cada pantalla hace una carga
puntual, muestra un indicador de carga y un mensaje de error con botón de reintento o
actualización. El login, el registro, la recuperación y el perfil pasan por `AuthRepository`.

El rol `SUPERVISOR` puede leer usuarios y cuadrillas, pero no crear, editar ni dar de baja
usuarios. `GET /api/health/db` permite diagnosticar en Render la ruta de SQLite, si existe la
tabla `usuarios` y cuántas filas tiene, sin exponer claves.

La URL base se define con la propiedad Gradle `smartvoltApiUrl` y queda en
`BuildConfig.API_BASE_URL`:

| Uso | Propiedad o URL |
|---|---|
| Emulador Android (por defecto) | `-PsmartvoltApiUrl=http://10.0.2.2:8080/` |
| Teléfono en la misma red | `-PsmartvoltApiUrl=http://IP_DEL_PC:8080/` |
| Producción (release) | `-PsmartvoltApiUrl=https://TU-SERVICIO.onrender.com/` |

El valor por defecto de debug es `http://10.0.2.2:8080/` (10.0.2.2 es el PC visto desde el
emulador). El valor por defecto de release es `https://smartvolt-api.onrender.com/`, que debe
reemplazarse por la URL real de Render o Railway. Para la demo, el manifiesto principal permite
HTTP, así que el APK firmado también puede apuntar a `http://IP_DEL_PC:8080/`. En producción se
recomienda volver a `usesCleartextTraffic=false` y usar HTTPS.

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
.\gradlew.bat testDebugUnitTest                                  # 29 pruebas unitarias
.\gradlew.bat assembleDebug                                      # APK debug
.\gradlew.bat assembleRelease                                    # APK release firmado
.\gradlew.bat jacocoTestReport                                   # cobertura HTML/XML
.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease --console=plain
```

La cobertura queda en `app/build/reports/jacoco/jacocoTestReport/html/index.html` y se
excluyen clases Android/Compose generadas.

Para apuntar a un teléfono físico o a producción:

```powershell
.\gradlew.bat assembleDebug -PsmartvoltApiUrl=http://192.168.1.36:8080/
.\gradlew.bat assembleRelease -PsmartvoltApiUrl=https://mi-servicio.onrender.com/
```

### Firma release

El keystore de demo está en `app/smartvolt-release.jks` (alias `smartvolt`) y sus credenciales
locales en `keystore.properties`. Ambos están en `.gitignore`; la plantilla pública es
`keystore.properties.example`. El APK firmado se genera con `assembleRelease` y en esta entrega
se copió a `C:\Users\juako\Desktop\SmartVolt-Asistencia.apk`.

## Limitaciones

GPS y BLE se probaron en emulador con datos simulados. La lectura de una baliza real exige un
teléfono físico y una baliza autorizada, así que la matriz de pruebas de campo sigue
pendiente. La ubicación simulada se advierte, pero no bloquea el registro, y no hay cola de
revisión.

El backend REST está en `backend/` y la app Android ya lo consume con Retrofit. Para probar sin
el backend levantado, las pantallas muestran el error de red y el botón de reintento; no hay
copia local de los datos.

## Backend

El microservicio está en `backend/`: Spring Boot 3.5.7, Java 17, JdbcTemplate y SQLite,
dockerizado con un volumen persistente en `/data`. Expone la API descrita en
[docs/api-rest.md](docs/api-rest.md) y se levanta con `docker compose up --build`.

```powershell
cd backend
$env:JAVA_HOME = "C:\Users\juako\.jdks\jdk-17.0.20.1+1"
.\gradlew.bat test
.\gradlew.bat bootRun       # http://localhost:8080

# Sembrar datos de demostración de noviembre de 2026
Invoke-RestMethod -Method Post http://localhost:8080/api/demo/seed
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
- [docs/api-rest.md](docs/api-rest.md): contrato de endpoints y JSON del backend.
- [backend/README.md](backend/README.md): comandos, Docker y despliegue del microservicio.
