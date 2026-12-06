# Modo offline local y backend de sincronización

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Que SmartVolt funcione sin backend con tres perfiles y la faena sembrados en Room, login local y sincronización posterior mediante WorkManager, manteniendo un backend Spring Boot reducido a sincronización.

**Architecture:** Room pasa a ser la fuente principal. La app autentica contra la tabla local de usuarios, guarda marcas y solicitudes en Room con estado pendiente y un `CoroutineWorker` las envía por lotes cuando hay red. El backend deja de autenticar usuarios y solo recibe sincronización y entrega la faena.

**Tech Stack:** Kotlin, Compose, Room, WorkManager, Retrofit, Gson, Spring Boot 3.5.7, JdbcTemplate, SQLite.

---

## Estructura de archivos

- `app/src/main/java/cl/smartvolt/asistencia/datos/local/`: entidades, DAOs, base Room, semilla y mapeos.
- `app/src/main/java/cl/smartvolt/asistencia/datos/`: repositorio offline, API de sincronización y contenedor.
- `app/src/main/java/cl/smartvolt/asistencia/sync/`: worker y programación de WorkManager.
- `app/src/main/java/cl/smartvolt/asistencia/util/Sesion.kt`: sesión persistida en SharedPreferences.
- `app/src/main/java/cl/smartvolt/asistencia/viewmodel/`: Login, Usuarios, Registro, Recuperar, Perfil y los ViewModels existentes adaptados al repositorio local.
- `backend/src/main/java/cl/smartvolt/api/controlador/`: `SaludControlador`, `FaenaControlador`, `SincronizacionControlador`.
- `backend/src/main/java/cl/smartvolt/api/servicio/`: `FaenaServicio`, `SincronizacionServicio`.
- `backend/src/test/java/cl/smartvolt/api/ApiTest.java`: 8 pruebas.
- `app/src/test/java/cl/smartvolt/asistencia/`: `GeocercaTest`, `ReporteMensualTest`, `SemillaLocalTest`, `LoginLocalTest`, `SincronizacionPendienteTest`.

### Task 1: Modelo local y semilla

**Files:**
- Modify: `app/src/main/java/cl/smartvolt/asistencia/datos/local/EntidadesLocales.kt`
- Modify: `app/src/main/java/cl/smartvolt/asistencia/datos/local/DaosLocales.kt`
- Modify: `app/src/main/java/cl/smartvolt/asistencia/datos/local/AppDatabase.kt`
- Create: `app/src/main/java/cl/smartvolt/asistencia/datos/local/SemillaLocal.kt`
- Test: `app/src/test/java/cl/smartvolt/asistencia/datos/SemillaLocalTest.kt`

- [ ] **Step 1: Escribir la prueba de semilla**

```kotlin
@Test
fun siembraTresPerfilesYUnaFaenaSinMarcas() = runBlocking {
    val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    SemillaLocal.sembrar(db.usuarioDao(), db.faenaDao())
    assertEquals(3, db.usuarioDao().contar())
    assertEquals("joaq.rojasl@duocuc.cl", db.usuarioDao().buscarPorCorreo("joaq.rojasl@duocuc.cl")?.correo)
    assertEquals("FAENA-DEMO-01", db.faenaDao().obtenerActiva()?.siteId)
    assertEquals(0, db.asistenciaDao().contar())
}
```

- [ ] **Step 2: Ejecutar la prueba**

Run: `.\gradlew.bat testDebugUnitTest --tests "*SemillaLocalTest*"`
Expected: FAIL porque `SemillaLocal` no existe.

- [ ] **Step 3: Implementar entidades y semilla**

La tabla `usuarios` debe tener `id`, `nombre`, `correo`, `claveHash`, `rol`, `faenaId`, `capatazId`, `activo`, `creadoMillis`. La tabla `faenas` conserva los campos actuales. La semilla inserta:

```kotlin
UsuarioLocal("ADM-001", "Joaquin Rojas", "joaq.rojasl@duocuc.cl", hash("admin1234"), "ADMIN", "FAENA-DEMO-01", null)
UsuarioLocal("CAP-001", "Julian Silva", "capataz@smartvolt.cl", hash("demo1234"), "CAPATAZ", "FAENA-DEMO-01", null)
UsuarioLocal("OBR-001", "Valentina Vargas", "obrero@smartvolt.cl", hash("demo1234"), "OBRERO", "FAENA-DEMO-01", "CAP-001")
```

La faena es `Faena Andes`, dirección `Camino a Farellones km 12, Lo Barnechea`, latitud `-33.35`, longitud `-70.52`, radio `300`, activa. No se insertan marcas ni solicitudes.

- [ ] **Step 4: Verificar y commit**

Run: `.\gradlew.bat testDebugUnitTest --tests "*SemillaLocalTest*"`
Expected: PASS. Commit `feat: agrega semilla local de perfiles y faena`.

### Task 2: Login local y sesión persistida

**Files:**
- Modify: `app/src/main/java/cl/smartvolt/asistencia/util/Sesion.kt`
- Modify: `app/src/main/java/cl/smartvolt/asistencia/viewmodel/LoginViewModel.kt`
- Modify: `app/src/main/java/cl/smartvolt/asistencia/ui/view/LoginView.kt`
- Modify: `app/src/main/java/cl/smartvolt/asistencia/AppNavHost.kt`
- Test: `app/src/test/java/cl/smartvolt/asistencia/viewmodel/LoginLocalTest.kt`

- [ ] **Step 1: Probar el login local**

```kotlin
@Test
fun aceptaLaCuentaSembradaYRechazaUnaClaveIncorrecta() = runTest {
    val repo = repositorioConSemilla()
    assertTrue(repo.autenticar("joaq.rojasl@duocuc.cl", "admin1234") != null)
    assertNull(repo.autenticar("joaq.rojasl@duocuc.cl", "otra"))
}
```

- [ ] **Step 2: Implementar `Sesion` persistida**

`Sesion` guarda `usuarioId`, `nombre`, `rol`, `faenaId` en SharedPreferences `smartvolt_sesion`. `iniciar(usuario)` guarda y publica la sesión; `cerrar()` borra; `actual()` la lee al arrancar. El login no llama a `/api/auth/login`.

- [ ] **Step 3: Adaptar LoginViewModel y AppNavHost**

`LoginViewModel` valida correo y clave, llama `repositorio.autenticar()`, y devuelve el `Usuario` local. `AppNavHost` inicia en Login si no hay sesión persistida; después de autenticar, navega a Principal. No hay chip de cuentas demo ni tarjeta de credenciales que dependa del backend; se puede mostrar una ayuda discreta con las tres cuentas locales.

- [ ] **Step 4: Verificar y commit**

Run: `.\gradlew.bat testDebugUnitTest --tests "*LoginLocalTest*"`
Expected: PASS. Commit `feat: agrega login local con sesion persistida`.

### Task 3: Repositorio offline y WorkManager

**Files:**
- Create: `app/src/main/java/cl/smartvolt/asistencia/datos/RepositorioOffline.kt`
- Create: `app/src/main/java/cl/smartvolt/asistencia/sync/SincronizacionWorker.kt`
- Create: `app/src/main/java/cl/smartvolt/asistencia/sync/ProgramadorSync.kt`
- Modify: `app/src/main/java/cl/smartvolt/asistencia/datos/Contenedor.kt`
- Modify: `app/src/main/java/cl/smartvolt/asistencia/datos/ApiService.kt`
- Modify: `app/src/main/java/cl/smartvolt/asistencia/datos/ApiCliente.kt`
- Modify: `app/build.gradle.kts` (WorkManager)
- Test: `app/src/test/java/cl/smartvolt/asistencia/datos/SincronizacionPendienteTest.kt`

- [ ] **Step 1: Probar que una marca nace pendiente**

```kotlin
@Test
fun guardarMarcaLaDejaPendienteYLaSincronizacionLaMarca() = runTest {
    val repo = repositorioConBaseEnMemoria()
    repo.guardarAsistencia(marcaDePrueba())
    assertEquals("PENDIENTE", repo.ultimaAsistencia()?.syncState)
    repo.marcarSincronizada("A-1")
    assertEquals("SINCRONIZADA", repo.ultimaAsistencia()?.syncState)
}
```

- [ ] **Step 2: Implementar el repositorio**

`RepositorioOffline` usa los DAOs de Room. `guardarAsistencia()` inserta con `syncState = "PENDIENTE"` y programa el worker. `sincronizarPendientes()` lee pendientes, llama `api.sincronizarMarcas(lote)`, y si responde 2xx marca cada id como `SINCRONIZADA`; si falla, los deja pendientes. `guardarSolicitud()` hace lo mismo con `/api/sync/solicitudes`. La faena se lee primero de Room y se refresca desde `/api/faenas/{siteId}` sin borrar datos locales.

- [ ] **Step 3: Implementar el worker**

`SincronizacionWorker` es un `CoroutineWorker` con `NetworkType.CONNECTED`, backoff exponencial y trabajo único `smartvolt-sync`. `ProgramadorSync.encolar(context)` se llama después de guardar una marca o solicitud. Si no hay backend configurado, el worker termina con `Result.success()` y deja los datos pendientes.

- [ ] **Step 4: Verificar y commit**

Run: `.\gradlew.bat testDebugUnitTest --tests "*SincronizacionPendienteTest*"`
Expected: PASS. Commit `feat: guarda marcas locales y sincroniza con workmanager`.

### Task 4: Backend de sincronización

**Files:**
- Create: `backend/src/main/java/cl/smartvolt/api/controlador/SincronizacionControlador.java`
- Create: `backend/src/main/java/cl/smartvolt/api/servicio/SincronizacionServicio.java`
- Modify: `backend/src/main/java/cl/smartvolt/api/controlador/FaenaControlador.java`
- Modify: `backend/src/main/java/cl/smartvolt/api/config/ConfiguracionWeb.java`
- Modify: `backend/src/main/java/cl/smartvolt/api/config/ConfiguracionSeguridad.java`
- Modify: `backend/src/main/java/cl/smartvolt/api/config/InicializadorBaseDatos.java`
- Delete: `backend/src/main/java/cl/smartvolt/api/controlador/AuthControlador.java`, `UsuarioControlador.java` y servicios/interceptores de autenticación que queden sin uso.
- Test: `backend/src/test/java/cl/smartvolt/api/ApiTest.java`

- [ ] **Step 1: Definir el contrato**

```text
GET  /api/health
GET  /api/faenas/{siteId}
POST /api/sync/marcas
POST /api/sync/solicitudes
PUT  /api/sync/faena
```

El cuerpo de marcas es una lista de asistencias con `id`, `workerId`, `siteId`, `timestampMillis`, `type`, `latitude`, `longitude`, `accuracyMeters`, `beaconId`, `rssi`, `mockSignal`, `syncState`. El backend inserta con `INSERT OR IGNORE` para ser idempotente y responde `{ "recibidas": N }`. El cuerpo de solicitudes es equivalente y responde `{ "recibidas": N }`. `PUT /api/sync/faena` recibe la faena completa y responde la faena guardada.

- [ ] **Step 2: Quitar autenticación**

`ConfiguracionWeb` deja públicas las rutas de sincronización y faena. Se eliminan el login, los tokens, los usuarios remotos y los interceptores de autenticación. Swagger se mantiene.

- [ ] **Step 3: Probar salud, faena, lote, idempotencia y error**

Run: `.\backend\gradlew.bat test --no-daemon`
Expected: 8 pruebas PASS.

- [ ] **Step 4: Commit**

Commit `refactor: simplifica el backend a sincronizacion offline`.

### Task 5: Adaptar ViewModels y pantallas

**Files:**
- Modify: `app/src/main/java/cl/smartvolt/asistencia/viewmodel/InicioViewModel.kt`, `AsistenciaViewModel.kt`, `HistorialViewModel.kt`, `PanelViewModel.kt`, `HorasExtraViewModel.kt`, `FaenaViewModel.kt`, `ReporteViewModel.kt`, `UsuariosViewModel.kt`, `CuadrillaViewModel.kt`, `PerfilViewModel.kt`, `RegistroViewModel.kt`, `RecuperarViewModel.kt`
- Modify: `app/src/main/java/cl/smartvolt/asistencia/ui/view/UsuariosView.kt`, `RegistroView.kt`, `RecuperarView.kt`, `PerfilView.kt`, `GestionView.kt`
- Test: los ViewModels locales que correspondan.

- [ ] **Step 1: Reemplazar el repositorio remoto**

Los ViewModels de datos leen de Room y no esperan respuesta del backend. `InicioViewModel` usa la faena y las marcas locales; `AsistenciaViewModel` guarda primero en Room; `HistorialViewModel`, `PanelViewModel`, `ReporteViewModel` leen Room; `HorasExtraViewModel` guarda local y programa sync; `FaenaViewModel` guarda local y programa sync.

- [ ] **Step 2: Usuarios, registro, recuperación y perfil locales**

`UsuariosViewModel` crea, edita y desactiva usuarios en Room. Si el admin restablece una clave, se actualiza el hash local. `RegistroViewModel` crea un obrero local; `RecuperarViewModel` permite al administrador cambiar una clave local; `PerfilViewModel` actualiza nombre y clave local. No se usan endpoints de usuarios.

- [ ] **Step 3: Ajustar textos y estados**

La app no debe decir "Sin conexión con el servidor" al iniciar sesión. El estado de sincronización debe mostrar "Pendiente" o "Sincronizada". El diálogo Servidor queda para configurar el backend de sincronización, no para autenticar.

- [ ] **Step 4: Verificar navegación y commit**

Run: `.\gradlew.bat testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL. Commit `feat: adapta pantallas al modo offline`.

### Task 6: Pruebas, documentación y cierre

**Files:**
- Modify: `README.md`, `docs/diseno-modo-offline.md`, `docs/api-rest.md`, `entrega/README-EJECUCION.md`
- Modify: `entrega/README-EXAMEN.md`, `entrega/run-backend.bat`
- Build: `app/build/outputs/apk/release/app-release.apk`, `backend/build/libs/smartvolt-api.jar`

- [ ] **Step 1: Ejecutar pruebas**

```bat
.\gradlew.bat testDebugUnitTest assembleRelease -PsmartvoltApiUrl=https://smartvolt-api-joaquin.onrender.com/ --no-configuration-cache
.\backend\gradlew.bat clean test bootJar --no-daemon
```

Expected: 12 pruebas de app y 8 de backend, 0 fallos.

- [ ] **Step 2: Probar sin backend**

Desinstalar la app, instalar el APK, abrir sin red, iniciar sesión con las tres cuentas locales, registrar una marca, abrir historial y reporte. La marca debe quedar pendiente. Después arrancar el backend y verificar la sincronización.

- [ ] **Step 3: Actualizar documentación y entrega**

Documentar que las cuentas y la faena se siembran en Room, que no hay marcas de ejemplo, que el backend es opcional y que `run-backend.bat` solo sirve para sincronizar. Actualizar tamaños del APK y del jar.

- [ ] **Step 4: Commit y push**

```bat
git add .
git commit -m "feat: implementa modo offline con room y sincronizacion"
git push origin main
```

## Criterios de aceptación

- La app abre e inicia sesión sin backend con las tres cuentas.
- Room contiene tres usuarios y una faena; no hay marcas iniciales.
- Las marcas y solicitudes se guardan localmente y quedan pendientes hasta sincronizar.
- El backend responde salud, faena y lotes sin login ni token.
- La app conserva roles, geocerca, BLE, horas extra, reporte, CSV, PDF y clima.
- Las 12 pruebas de app y las 8 de backend pasan.
- El APK y el jar se actualizan y se publican en el repositorio.
