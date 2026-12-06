## 1. Alcance

Revisé **59 archivos** en solo lectura, sin modificar nada ni ejecutar builds/tests:

- **45 Java**: 44 en `backend/src/main/java` + `ApiTest.java`.
- **14 de configuración/despliegue/documentación**: `application.properties`, `backend/build.gradle.kts`, `backend/settings.gradle.kts`, `backend/Dockerfile`, `docker-compose.yml`, `render.yaml`, `railway.json`, `.dockerignore`, `.gitignore`, `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `backend/README.md`, `docs/api-rest.md`.

Directorios revisados: `controlador`, `servicio`, `repositorio`, `modelo`, `dto`, `config`, `error`, `seguridad`, `src/test/java/cl/smartvolt/api`, `src/main/resources`, raíz del backend y raíz del repositorio.

Contexto: rama `pruebas-reducidas`. El árbol de trabajo tiene eliminados `EftApiTest` y `UsuarioApiTest`; quedan **8 pruebas** en `ApiTest`.

---

## 2. Hallazgos

### Crítica

**1. Credenciales del administrador por defecto versionadas**
- `render.yaml:17-18`, `application.properties:17`, `InicializadorBaseDatos.java:48`.
- Falla: el único ADMIN se siembra con `admin1234` y correo personal; ambos están en el repositorio. Al desplegar el blueprint en Render, cualquiera que lea el repo entra como administrador.
- Corrección: quitar el valor de `render.yaml` (usar `sync: false`), definirlo en el dashboard de Render y rotarlo. Dejar `admin1234` solo para un perfil local, nunca para producción.

### Alta

**2. Recuperación de clave entrega la nueva clave a cualquiera**
- `UsuarioServicio.java:97-130` (especialmente `:130`), `RecuperacionRespuesta.java:7`, `AuthControlador.java:50-53`.
- Falla: `POST /api/auth/recuperar` es público; si el correo existe, devuelve `claveTemporal` en el JSON. Cualquiera que conozca el correo de un OBRERO, CAPATAZ o SUPERVISOR toma la cuenta. Repetirlo bloquea al usuario. El ADMIN está excluido (`:112`), pero el resto no.
- Corrección: no devolver la clave. Para la demo, restringir la recuperación a un ADMIN autenticado o generar un token de un solo uso enviado por correo. Si se mantiene, limitar por IP/correo y caducar la clave temporal.

**3. Cambiar o recuperar la clave no invalida las sesiones abiertas**
- `UsuarioServicio.java:129` y `:166`; `AutenticacionServicio.java:36,79-83`.
- Falla: se actualiza el hash, pero los tokens anteriores siguen válidos hasta 12 h. Un token robado sobrevive al cambio de clave.
- Corrección: agregar `cerrarSesionesDe(usuarioId)` en `AutenticacionServicio` (recorrer el mapa y eliminar las sesiones de ese usuario) y llamarlo después de `recuperar` y `actualizarPerfil`.

### Media

**4. Sin límite de intentos ni de sesiones**
- `AutenticacionServicio.java:47-63,69-77`; `UsuarioServicio.java:97`.
- Falla: login, registro y recuperación no tienen rate limit; además cada login crea una sesión nueva sin tope. Un atacante con una cuenta puede inflar el mapa en memoria o probar claves sin bloqueo.
- Corrección: filtro simple en memoria por IP/correo para `/api/auth/login`, `/api/auth/recuperar` y `/api/auth/registro`; limitar sesiones por usuario (por ejemplo, 5).

**5. El PUT de faena puede escribir datos viejos con versión nueva**
- `FaenaServicio.java:64-82`; `FaenaRepositorio.java:43-65`.
- Falla: si llega `perimeterVersion` menor, se conserva el número anterior pero **se sobrescriben latitud, longitud y radio con los datos viejos del cuerpo**. El test solo verifica que el número no baje, no que las coordenadas no retrocedan. En concurrencia, dos PUT también pueden dejar la versión anterior.
- Corrección: si `versionEntrante < versionAnterior`, responder 409 y no escribir; o hacer el UPSERT con `perimeterVersion = MAX(faenas.perimeterVersion, excluded.perimeterVersion)` y actualizar coordenadas solo si la versión entrante es mayor o igual.

**6. Dos ADMIN pueden decidir la misma solicitud**
- `SolicitudServicio.java:140-151`; `SolicitudRepositorio.java:111-124`.
- Falla: se lee el estado `PENDIENTE`, se valida y luego se actualiza sin condición. Dos peticiones simultáneas pueden aprobar y rechazar; gana la última.
- Corrección: `UPDATE ... SET status = ? ... WHERE approvalId = ? AND status = 'PENDIENTE'`; si `updateCount == 0`, responder 409 “ya fue decidida”.

**7. SQLite en Render y fallback silencioso**
- `render.yaml:5,12`; `application.properties:5`; `ConfiguracionBaseDatos.java:55-61`.
- Falla: Render free usa `/tmp`, que se borra al reiniciar o suspender. Además, si `/data` no es escribible, el backend cambia en silencio a `/tmp/smartvolt.db`, pudiendo dejar datos en dos archivos distintos.
- Corrección: para demo, aceptar y documentar el reinicio; para persistencia real, usar disco de Render (plan pago) o Postgres. Evitar el fallback silencioso: registrar error y fallar, o exponer claramente la ruta efectiva.

**8. Docker declara volumen `/data` pero la imagen usa `/tmp`**
- `Dockerfile:29,31`; `backend/README.md:120`.
- Falla: la imagen define `SMARTVOLT_DB_PATH=/tmp/smartvolt-usuarios.db` y `VOLUME ["/data"]`. El `docker run ... -v smartvolt-data:/data` del README no pasa `-e`, así que el volumen queda sin uso y los datos se pierden al eliminar el contenedor.
- Corrección: `ENV SMARTVOLT_DB_PATH=/data/smartvolt.db` en la imagen (Render lo sobrescribe con `/tmp`) o agregar `-e SMARTVOLT_DB_PATH=/data/smartvolt.db` al comando del README.

**9. ADMIN sembrado con clave vacía o solo espacios**
- `InicializadorBaseDatos.java:159-171`.
- Falla: si `ADMIN_CLAVE` viene vacía o con menos de 6 caracteres, solo se registra un warning y se siembra el hash de `""` o de espacios. El login rechaza claves en blanco (`AutenticacionServicio.java:50`), así que la API queda sin administrador utilizable.
- Corrección: validar `adminClave == null || adminClave.isBlank() || adminClave.length() < 6` y fallar el arranque con un mensaje claro, o no sembrar el admin y avisar. No codificar un hash vacío.

**10. Registro acepta una clave de solo espacios**
- `UsuarioServicio.java:75,357-362`; `AutenticacionServicio.java:50`.
- Falla: `validarClaveObligatoria` solo comprueba longitud. Una clave de 6 espacios se registra y devuelve token; al cerrar sesión, el login la rechaza por `isBlank()`, dejando la cuenta inutilizable.
- Corrección: rechazar `clave.isBlank()` en `validarClaveObligatoria` (y, opcionalmente, limitar a 72 bytes por BCrypt).

**11. Asistencia confía en hora, GPS y tipo del cliente**
- `AsistenciaServicio.java:70-101,121-123`.
- Falla: se acepta cualquier `timestampMillis > 0` (incluso futuro), no se exige que la faena esté `active`, no se valida la geocerca contra `faenas` y no se impide un segundo CHECK_IN o un CHECK_OUT sin entrada. Las coordenadas solo se validan por rango, no por distancia ni precisión. La app valida en el teléfono, pero la API no.
- Corrección: rechazar timestamps futuros con tolerancia (por ejemplo, +5 min); cargar la faena y exigir `active`; opcionalmente, calcular distancia Haversine contra el centro y radio. La validación de secuencia/duplicado lógico puede quedar documentada como limitación si se decide que la app es la fuente de verdad.

**12. Sin migraciones ni índices**
- `InicializadorBaseDatos.java:66-127`.
- Falla: `CREATE TABLE IF NOT EXISTS` no agrega columnas a una base ya creada. Si se cambia el esquema y se conserva el volumen, la API arranca pero las consultas fallan. Tampoco hay índices para los filtros por `workerId`, `siteId` y fechas.
- Corrección: agregar `CREATE INDEX IF NOT EXISTS` para asistencias y solicitudes; usar `PRAGMA user_version` y migraciones pequeñas con `ALTER TABLE` cuando cambie el esquema.

**13. Cobertura de pruebas reducida**
- `ApiTest.java` (8 pruebas).
- Falla: se eliminaron `EftApiTest` y `UsuarioApiTest`; ya no se prueban login incorrecto, usuario inactivo, logout/expiración, registro, recuperación, perfil, CRUD de usuarios, último administrador, SUPERVISOR sin escritura, alcance de CAPATAZ/OBRERO ni validaciones 400.
- Corrección: restaurar al menos esos casos; no hace falta volver a 33 pruebas, pero sí cubrir las reglas de autorización y el ciclo de sesión.

### Baja

- **`/api/health/db` público** (`SaludControlador.java:50-66`): expone ruta absoluta y cantidad de usuarios. Corregir: exigir ADMIN o devolver solo un booleano.
- **ADMIN sin recuperación** (`UsuarioServicio.java:112-115`): si el único admin olvida su clave, no hay reset por API. Documentar un reset por consola/DB o una variable de recuperación.
- **OBRERO autorregistrado no editable con PUT parcial** (`UsuarioServicio.java:264-269,381-384`): si no tiene capataz y el ADMIN envía solo nombre/correo, el PUT falla porque exige capataz. Permitir `capatazId` nulo cuando el actual también lo es, o exigir que la app lo envíe.
- **Capataz de otra faena** (`UsuarioServicio.java:389-397`): no se compara `capataz.faenaId()` con la faena del OBRERO. En multi-faena, un capataz podría ver cuadrillas ajenas.
- **Cuadrilla incluye inactivos** (`UsuarioRepositorio.java:78-87`): agregar `AND activo = 1` si la cuadrilla debe mostrar solo vigentes.
- **Latitud/longitud 0 rechazadas** (`FaenaServicio.java:48-50`): (0, -70) es una coordenada válida. Quitar esa validación; el rango ya es suficiente.
- **Campos ignorados sin documentar** (`FaenaSolicitud.java:8`, `DecisionSolicitud.java:9-11`): `siteId`, `approverId` y `approverRole` se aceptan pero no se usan. Documentarlo o quitarlos del DTO.
- **Errores de protocolo como 500** (`ManejadorErrores.java:80-84`): `MethodArgumentTypeMismatchException` o `HttpMediaTypeNotAcceptableException` caen en el handler genérico. Agregar handlers 400/406.
- **Rutas protegidas hardcodeadas** (`ConfiguracionWeb.java:30-45`): un futuro endpoint `/api/auth/...` quedaría público por defecto; además no hay CORS. Documentar la lista o usar `"/api/**"` con exclusiones.
- **Código muerto**: `ApiTest.crearSupervisor` (`:453-471`), `AsistenciaRepositorio.borrarTodas/contar` (`:92-99`) y `SolicitudRepositorio.borrarTodas/contar` (`:126-134`). Eliminar.
- **Documentación desactualizada**: `docs/api-rest.md:150` permite `CANCELADA` pero el servicio solo acepta `APROBADA`/`RECHAZADA`; `backend/README.md:274-281` dice 33 pruebas en 3 archivos; `AutorizacionFaenaInterceptor.java:16` dice que la lectura es pública, pero `ConfiguracionWeb` y el test exigen token; `ConfiguracionSeguridad.java:10-11` habla solo de `/api/usuarios`.
- **Carrera del último administrador** (`UsuarioServicio.java:236-241,291-299`): el chequeo y el UPDATE no son atómicos. Solo es explotable si existieran dos admins, cosa que la API no permite crear.
- **Sin paginación** (`AsistenciaRepositorio.java:39-62`, `SolicitudRepositorio.java:40-64`): con muchos registros la respuesta crece sin límite. Agregar `LIMIT` o filtros de fecha.
- **Enumeración de correos** (`UsuarioServicio.java:351-353`): el registro responde 409 si el correo existe. Es habitual, pero revela cuentas. El login ya usa mensaje genérico.
- **Sin límite de tamaño de cuerpo/campos**: `reason`, `decisionNote`, `beaconId`, `syncState` e `id` no tienen máximo. Bajo riesgo de abuso de memoria/DB.
- **Build Docker sin tests** (`Dockerfile:16`): `bootJar` no ejecuta pruebas. Agregar `check` en CI, no necesariamente en la imagen.
- **Health no valida esquema** (`SaludControlador.java:34-43`): `SELECT 1` puede dar OK con tablas faltantes. Incluir la comprobación de `sqlite_master` o usar `/health/db`.
- **Ruta por defecto `/tmp` en Windows** (`application.properties:5`): en local termina en `C:\tmp`; documentar `SMARTVOLT_DB_PATH=./data/smartvolt.db` para desarrollo.

---

## 3. Las 8 pruebas de `ApiTest`

**Qué cubren**
1. `faenaGetExigeTokenYDevuelveLaFaenaSembrada`: 401 sin token y lectura de la faena sembrada.
2. `faenaPutGuardaEIncrementaVersion`: PUT con ADMIN y versión que no baja.
3. `asistenciaPostTomaWorkerYSiteDelToken`: el cuerpo no puede cambiar `workerId`/`siteId` y el listado ordena por fecha.
4. `asistenciaDuplicadaResponde409`: PK duplicada.
5. `solicitudPostSoloObreroYConDatosDelToken`: solo OBRERO crea; worker/site/status salen del token; duplicado 409.
6. `solicitudPatchSoloAdminYPendiente`: solo ADMIN decide; se ignora el aprobador del cuerpo; no se redecide; no se autoaprueba.
7. `sinTokenLasRutasCerradasResponden401`: asistencias, solicitudes y faenas sin token.
8. `erroresDeProtocoloRespondenSuCodigo`: 404, 405 y 415.

**Riesgos que quedan sin probar**
- Login incorrecto, usuario inactivo, token vencido, logout y reutilización de token.
- Registro, recuperación de clave, cambio de perfil y cambio de clave con sesiones abiertas.
- Creación/edición/baja lógica de usuarios, correo duplicado y regla del último administrador.
- SUPERVISOR intentando escribir usuarios o faena (403).
- Alcance de CAPATAZ y OBRERO en asistencias/solicitudes (que no vean datos ajenos).
- Validaciones 400: tipo de marca, coordenadas, fechas, versión de faena, campos faltantes.
- PUT de faena con versión menor no debe sobrescribir coordenadas (hoy el test solo mira el número).
- `/api/health` y `/api/health/db`.

**Calidad**: son pruebas de integración reales con MockMvc y SQLite, bien orientadas a invariantes de seguridad. Son frágiles ante cambios de `ADMIN_CORREO`/`ADMIN_CLAVE` porque repiten las credenciales por defecto. `crearSupervisor` quedó sin uso y el test de asistencia usa un token ADMIN, así que no ejercita el camino OBRERO.

---

## 4. Archivos/funciones importantes sin comentarios

La mayoría tiene comentario de clase, pero falta comentario de método en la lógica que más se va a leer:

| Archivo | Funciones/campos sin comentario |
|---|---|
| `UsuarioServicio.java` | `listar` (170), `crear` (188), `actualizar` (218), `darDeBaja` (291), `exigirAdmin` (316), `cuadrilla` (174), `validarNombre/Correo/Clave/Capataz` (332-398), `parseRol*` (400-428), `nuevoId`/`generarClaveTemporal` (434-447) |
| `AutenticacionServicio.java` | `iniciarSesion` (47), `cerrarSesion` (79), `normalizarCorreo` (118), `limpiarSesionesExpiradas` (122) |
| `FaenaServicio.java` | `obtener` (23) |
| Repositorios (4) | Todos los métodos; en especial los filtros dinámicos de usuarios/asistencias/solicitudes y el UPSERT de faena |
| `InicializadorBaseDatos.java` | `run` (60), `crearTablas` (66), `sembrarFaenaPorDefecto` (129), `sembrarAdmin` (146) |
| `ConfiguracionBaseDatos.java` | `dataSource` (27), `resolverRutaEscribible` (40) |
| `ManejadorErrores.java` | Todos los `@ExceptionHandler` (28-84) |
| `SaludControlador.java` | `salud` (35), `rutaBaseDatos` (68) |
| Seguridad/`ConfiguracionWeb` | `preHandle` (30/29), `addInterceptors` (29) |
| Controladores | Métodos de endpoint; solo hay comentario de clase |
| `ApiTest.java` | Los 8 tests y helpers; `crearSupervisor` (453) además está sin uso |

---

## 5. Cinco prioridades de corrección

1. **Quitar la clave admin por defecto** de `render.yaml`, `application.properties` y la documentación; configurarla como secreto en Render y rotarla.
2. **Arreglar la recuperación de clave**: no devolver `claveTemporal` y cerrar todas las sesiones del usuario al cambiar o recuperar la clave.
3. **Hacer atómicas las decisiones de solicitud y la versión de faena**: `UPDATE ... WHERE status='PENDIENTE'` y rechazo/`MAX` para `perimeterVersion`.
4. **Corregir persistencia y arranque**: Render `/tmp` (disco o reset documentado), `ENV` de Docker a `/data`, fallback silencioso y seed de admin con clave vacía/espacios.
5. **Recuperar cobertura de pruebas y corregir documentación**: auth, usuarios, roles, validaciones y los textos de `README`/`api-rest.md`.

---

## 6. Veredicto

El backend se puede presentar como **demo académica**: la autorización por rol está bien resuelta, el SQL está parametrizado, las claves usan BCrypt y los campos sensibles del cuerpo se ignoran correctamente. **No debe exponerse públicamente tal como está**: el riesgo residual principal es la clave de administrador por defecto (crítico) y la recuperación de clave que entrega la nueva contraseña (alto); después quedan la pérdida de datos en Render free y la cobertura reducida de pruebas.
