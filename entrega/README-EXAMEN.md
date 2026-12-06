# SmartVolt Asistencia - Entrega EFT DSY1105

Aplicación Android para registrar la asistencia del personal en faena, con validación de
presencia por GPS y Bluetooth BLE, panel de supervisión, reporte mensual exportable y un
microservicio Spring Boot con base SQLite.

| Dato | Valor |
|---|---|
| Nombre del proyecto | SmartVolt Asistencia |
| Asignatura | DSY1105 - Desarrollo de Aplicaciones Móviles |
| Evaluación | Examen Final Transversal (EFT) |
| Integrantes | **Joaquín Rojas, Julián Silva y Valentina Vargas** |
| Paquete Android | `cl.smartvolt.asistencia` |
| Repositorio | https://github.com/JoaquinR0jas/SmartVolt-Asistencia |
| APK firmado | `entrega/SmartVolt-Asistencia.apk` |
| Keystore | `entrega/smartvolt-release.jks` + `entrega/keystore.properties` |
| Backend ejecutable | `entrega/smartvolt-api.jar` |

## Funcionalidades

- **Login contra el backend** con token Bearer y sesión persistida en memoria.
- **Registro público** de cuentas; siempre crea el rol `OBRERO`.
- **Recuperación de contraseña** con clave temporal generada por el backend (visible en la
  pantalla para la demo, sin correo real).
- **Edición de perfil**: nombre, correo y clave opcional.
- **Marcación de entrada y salida** con GPS, geocerca de la faena y baliza BLE cercana.
- **Historial** de marcas propias y estado de sincronización.
- **Solicitud de horas extra** con fecha, horario y motivo; aprobación o rechazo con motivo
  obligatorio por parte del administrador.
- **Panel de faena** con presentes, salidas y marcas pendientes.
- **Cuadrilla** del capataz.
- **Reporte mensual** con navegación por mes y exportación a **CSV** y **PDF**.
- **Administración de usuarios**: crear obreros, capataces y supervisores; desactivar cuentas.
- **Clima de la faena** consumido desde Open-Meteo y mostrado en Inicio.
- **Caché local con Room**: si falla la red se muestran los últimos datos guardados con el
  aviso "Mostrando datos guardados".
- **URL del servidor configurable** en la app, sin recompilar.

## Cuatro roles

| Rol | Permisos principales |
|---|---|
| `ADMIN` | Acceso total: usuarios, faena, panel, reporte, horas extra. Crea y desactiva cuentas. |
| `SUPERVISOR` | Panel, reporte y lista de usuarios **solo lectura**. No edita faena ni usuarios. |
| `CAPATAZ` | Panel y consulta de su propia cuadrilla. No administra usuarios. |
| `OBRERO` | Marca entrada/salida, ve su historial, solicita horas extra y edita su perfil. |

Cuentas sembradas por el backend al arrancar con una base nueva:

```
Administrador
Correo: joaq.rojasl@duocuc.cl
Clave:  admin1234

Capataz
Correo: capataz@smartvolt.cl
Clave:  demo1234

Obrero
Correo: obrero@smartvolt.cl
Clave:  demo1234
```

El obrero queda asignado a la cuadrilla del capataz. Las cuentas no se duplican si
el correo ya existe. El administrador se puede cambiar con `ADMIN_CORREO` y
`ADMIN_CLAVE` antes de arrancar el backend.

## Arquitectura

```
Android (Kotlin + Jetpack Compose + MVVM)
  ├── Retrofit + Gson  →  microservicio Spring Boot (SQLite)
  ├── Room + KSP       →  caché local smartvolt_cache.db
  ├── Retrofit aparte  →  Open-Meteo (clima)
  └── SharedPreferences→  URL del servidor configurable
```

### Microservicio Spring Boot

- Java 17, Spring Boot 3.5.7, JdbcTemplate y SQLite.
- Puerto 8080.
- Ruta de la base configurable con `SMARTVOLT_DB_PATH`; por defecto usa
  `/tmp/smartvolt-usuarios.db` y cae a `/tmp/smartvolt.db` si la ruta no es escribible.
- Docker con volumen persistente en `/data` y `docker-compose.yml` en la raíz del proyecto.
- `GET /api/health` y `GET /api/health/db` para diagnóstico.

### Persistencia local Room

`smartvolt_cache.db` guarda faena, asistencias, solicitudes y usuarios. `RepositorioConCache`
intenta primero el backend, guarda la copia y la devuelve; si la red falla, lee Room y marca
`usandoCache=true`. Las escrituras van al backend y luego a la caché.

### API externa Open-Meteo

```
GET https://api.open-meteo.com/v1/forecast?latitude=...&longitude=...&current=temperature_2m,wind_speed_10m,precipitation&timezone=auto
```

No requiere clave. Se muestra temperatura, viento y precipitación en la tarjeta
"Clima en la faena". Usa un cliente Retrofit separado, por lo que la URL configurable del
backend no lo afecta.

### Dos recursos nativos

1. **GPS / ubicación**: `FusedLocationProviderClient`, geocerca alrededor de la faena y
   validación de distancia antes de permitir la marca.
2. **Bluetooth Low Energy**: escaneo de la baliza autorizada para comprobar presencia física.

Además se usan notificaciones locales y el selector de archivos de Android (SAF) para exportar
CSV/PDF sin pedir permisos de almacenamiento.

## Endpoints propios (backend)

| Método | Ruta | Rol | Descripción |
|---|---|---|---|
| GET | `/api/health` | público | Estado del servicio. |
| GET | `/api/health/db` | `ADMIN` | Ruta de SQLite, existencia y filas de `usuarios`. |
| POST | `/api/auth/login` | público | Login; devuelve token y usuario. |
| POST | `/api/auth/registro` | público | Registro; crea `OBRERO` y devuelve sesión. |
| POST | `/api/auth/recuperar` | público | Genera clave temporal sin revelar si el correo existe. |
| PUT | `/api/auth/perfil` | autenticado | Actualiza nombre, correo y clave opcional. |
| POST | `/api/auth/logout` | autenticado | Invalida el token. |
| GET | `/api/auth/me` | autenticado | Usuario de la sesión. |
| GET | `/api/faenas/{siteId}` | autenticado | Datos de la faena. |
| PUT | `/api/faenas/{siteId}` | `ADMIN` | Actualiza la faena. |
| GET | `/api/asistencias` | autenticado | Lista asistencias. |
| POST | `/api/asistencias` | autenticado | Registra una marca. |
| GET | `/api/solicitudes` | autenticado | Lista solicitudes de horas extra. |
| POST | `/api/solicitudes` | autenticado | Crea una solicitud. |
| PATCH | `/api/solicitudes/{approvalId}` | `ADMIN` | Aprueba o rechaza con motivo. |
| GET | `/api/usuarios` | `ADMIN`, `SUPERVISOR` | Lista usuarios con filtros `rol` y `capatazId`. |
| GET | `/api/usuarios/cuadrilla/{capatazId}` | `ADMIN`, `SUPERVISOR`, ese `CAPATAZ` | Cuadrilla del capataz. |
| POST | `/api/usuarios` | `ADMIN` | Crea `OBRERO`, `CAPATAZ` o `SUPERVISOR`. |
| PUT | `/api/usuarios/{id}` | `ADMIN` | Edita un usuario. |
| DELETE | `/api/usuarios/{id}` | `ADMIN` | Desactiva un usuario. |

El contrato completo está en `../docs/api-rest.md`.

## Cómo ejecutar el backend local

### Opción A - JAR de la entrega (Windows)

```bat
cd entrega
run-backend.bat
```

El script usa `JAVA_HOME` o el `java` del PATH, crea una base temporal y publica en
`http://localhost:8080`. También se puede ejecutar a mano:

```bat
java -jar smartvolt-api.jar --server.port=8080
```

Variables opcionales:

```bat
set SMARTVOLT_DB_PATH=C:\ruta\smartvolt.db
set ADMIN_CORREO=joaq.rojasl@duocuc.cl
set ADMIN_CLAVE=admin1234
```

### Opción B - Gradle

```powershell
cd backend
$env:JAVA_HOME = "C:\ruta\a\jdk-17"
.\gradlew.bat bootRun
```

### Opción C - Docker

```powershell
cd .
docker compose up --build
```

El `docker-compose.yml` monta un volumen persistente para SQLite y expone el puerto 8080.

Verificación rápida:

```powershell
Invoke-RestMethod http://localhost:8080/api/health
Invoke-RestMethod -Method Post http://localhost:8080/api/auth/login `
  -ContentType "application/json" `
  -Body '{"correo":"joaq.rojasl@duocuc.cl","clave":"admin1234"}'
```

## Cómo cambiar la URL del servidor en la app

1. Abrir la app y quedarse en **Inicia sesión**.
2. Tocar la fila **Servidor: …**.
3. Escribir la URL base y tocar **Probar** (consulta `GET /api/health`).
4. Si aparece "Conexión OK", tocar **Guardar**.

| Entorno | URL |
|---|---|
| Emulador Android | `http://10.0.2.2:8080/` |
| Teléfono en la misma red | `http://IP_DEL_PC:8080/` |
| Producción | `https://smartvolt-api-joaquin.onrender.com/` |

La URL queda en `SharedPreferences` (`smartvolt_servidor`); si no se guarda ninguna se usa
`BuildConfig.API_BASE_URL`.

> **Estado de Render:** al cierre de la entrega el servicio público respondió HTTP 500 en
> `/api/health/db` y `/api/auth/login`. La app y la demo funcionan con el backend local del
> JAR o de Docker usando `http://10.0.2.2:8080/` (emulador) o `http://IP_DEL_PC:8080/`
> (teléfono). La URL de Render se puede volver a probar desde el diálogo Servidor cuando el
> servicio esté sano.

## Cómo compilar la app

Requisitos: Android Studio reciente, JDK 17 y Android SDK. Crear `local.properties` con:

```properties
sdk.dir=C\:\\Users\\TU_USUARIO\\AppData\\Local\\Android\\Sdk
```

```powershell
cd .
.\gradlew.bat assembleDebug
.\gradlew.bat assembleRelease -PsmartvoltApiUrl=https://smartvolt-api-joaquin.onrender.com/
```

El APK release queda en `app/build/outputs/apk/release/app-release.apk`. La firma release usa
`app/smartvolt-release.jks` y `keystore.properties` (alias `smartvolt`). El APK incluido está
firmado con **APK Signature Scheme v2**.

## Pruebas y cobertura

Backend:

```powershell
cd backend
.\gradlew.bat clean test bootJar --console=plain
```

- 8 pruebas, 0 fallos.
- Reporte: `backend/build/reports/tests/test/index.html`.

App:

```powershell
cd .
.\gradlew.bat testDebugUnitTest assembleRelease `
  -PsmartvoltApiUrl=https://smartvolt-api-joaquin.onrender.com/ `
  --no-configuration-cache --console=plain
.\gradlew.bat jacocoTestReport --no-configuration-cache --console=plain
```

- 12 pruebas, 0 fallos.
- JaCoCo sobre la lógica (`viewmodel/`, `datos/`, `modelo/`, `util/`):
  7,01 % de líneas y 4,49 % de ramas.
- El conjunto se redujo a 20 pruebas (12 de app y 8 de backend) por decisión de alcance. La
  cobertura ya no cumple el 80 % que pide el EFT.
- Reporte: `app/build/reports/jacoco/jacocoTestReport/html/index.html`.

## Contenido de la entrega

```
repositorio/
├── app/                       App Android
├── backend/                   Microservicio Spring Boot
├── docs/                      Contrato, guías y auditorías
└── entrega/
    ├── SmartVolt-Asistencia.apk
    ├── smartvolt-api.jar
    ├── smartvolt-release.jks
    ├── keystore.properties
    ├── run-backend.bat
    ├── README-EXAMEN.md
    ├── README-EJECUCION.md
    ├── SmartVolt-Guia-Simple.docx
    ├── SmartVolt-Guia-Simple.pdf
    ├── SmartVolt-Guion-Exposicion.docx
    └── SmartVolt-Guion-Exposicion.pdf
```

## Notas de seguridad y alcance

- Es un MVP académico; las cuentas y los datos son ficticios.
- `keystore.properties` contiene las claves de firma y se entrega junto al `.jks` para poder
  recompilar el APK. No se usa para datos reales.
- La recuperación devuelve la clave temporal en la respuesta solo para completar la demo; en
  producción se enviaría por correo y no se mostraría en pantalla.
- La caché Room es de solo lectura cuando no hay red; las escrituras requieren conexión.

