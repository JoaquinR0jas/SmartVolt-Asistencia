# Auditoría SmartVolt — rama `pruebas-reducidas`

Auditoría **solo lectura**: no modifiqué archivos, no hice commit y no ejecuté builds ni tests. Todo el análisis es estático.

## 1. Alcance revisado

| Área | Archivos |
|---|---:|
| `app/src/main/java` | **70 Kotlin** (10.731 líneas) |
| `app/src/test` | **2 Kotlin** (12 pruebas) |
| `app/src/androidTest` | 1 Kotlin |
| Manifiestos | 2 (`main` y `debug`) |
| Recursos XML | 9 |
| Gradle/config | `app/build.gradle.kts`, `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `libs.versions.toml`, wrapper, `.gitignore` |
| Backend | 44 Java inventariados; 20 leídos completos para contrato/seguridad |
| Docs | `README.md`, `docs/api-rest.md` |

Directorios de la app: `datos/` (10), `datos/local/` (4), `modelo/` (7), `ui/components/` (2), `ui/theme/` (3), `ui/view/` (16), `util/` (13), `viewmodel/` (13), raíz (2: `MainActivity`, `AppNavHost`).

## 2. Hallazgos

### Críticos

- **[C1] `backend/.../servicio/UsuarioServicio.java:97-130` + `RecuperarView.kt:159-200`** — La recuperación de clave solo pide el correo, no prueba identidad y devuelve la clave temporal en la respuesta. Cualquiera que conozca un correo no-ADMIN puede tomar la cuenta. Ocurre llamando a `POST /api/auth/recuperar`. Corregir: no devolver `claveTemporal`, enviarla por un canal verificado, invalidar las sesiones del usuario y limitar intentos. Es una **limitación declarada** en `README.md:236`, pero es crítica si el backend se publica.
- **[C2] `render.yaml:13-18` + `backend/.../application.properties:15-17`** — El administrador inicial y su clave (`admin1234`) están versionados y el README los publica. En el backend desplegado cualquiera entra como ADMIN. Corregir: exigir `ADMIN_CLAVE` por secreto, fallar el arranque si queda la clave por defecto y rotarla.
- **[C3] `keystore.properties` + `app/smartvolt-release.jks`** — Ambos están trackeados en Git (`git ls-files` los lista). Quien tenga el repositorio puede firmar APKs como SmartVolt. Es intencional para la entrega, pero es un riesgo de cadena de suministro. Corregir: sacarlos del repo, usar un secreto de CI y rotar la clave.

### Altos

- **[A1] `app/src/main/AndroidManifest.xml:51` + `util/Servidor.kt:43-63`** — El manifiesto principal permite tráfico HTTP y la app acepta cualquier servidor `http://`. En release, credenciales y token pueden viajar sin TLS. Ocurre al compilar release sin `-PsmartvoltApiUrl` HTTPS o al guardar una URL HTTP. Corregir: `usesCleartextTraffic=false` en `main`, mantener `true` solo en `debug`, y rechazar `http://` fuera de debug. Está reconocido en el README, pero sigue siendo un riesgo real.
- **[A2] `AppNavHost.kt:83-112` + `datos/Errores.kt:16-22` + `application.properties:11`** — El token dura 12 h y, al recibir 401, la app solo muestra “Sesión expirada”; no cierra `Sesion`, no limpia la caché y no vuelve al login. Ocurre tras 12 h o cuando Render reinicia el backend. Corregir: detectar 401 de forma central (interceptor/repositorio), cerrar sesión y emitir un evento que `AppNavHost` observe para navegar al login.
- **[A3] `backend/.../servicio/AsistenciaServicio.java:62-131`** — El servidor confía en el cliente: acepta coordenadas, baliza y `timestampMillis` arbitrarios; solo valida rangos. Un token válido puede crear una marca desde cualquier lugar. Corregir: validar contra el centro/radio de la faena, una baliza permitida y una ventana de tiempo; o documentar explícitamente que la asistencia es “declarativa” en el MVP.
- **[A4] `viewmodel/AsistenciaViewModel.kt:63` y `:253`** — Después de registrar la primera salida no se puede volver a entrar: `puedeEntrar` y el guard usan `jornada.tieneEntrada`, no `entradaAbierta`. El reporte sí soporta varios pares (`ReporteMensual.kt:116-136` y su prueba). Ocurre con colación o turnos partidos. Corregir: `puedeEntrar = puedeRegistrar && !jornada.entradaAbierta` y bloquear solo si hay una entrada abierta.
- **[A5] `backend/.../UsuarioServicio.java:77-87` + `UsuariosView.kt:196-326`** — El registro público crea OBRERO con `capatazId = null`; la pantalla de Usuarios solo crea y desactiva, no edita. Los trabajadores autorregistrados nunca aparecen en “Mi cuadrilla”. Corregir: agregar un diálogo pequeño para asignar capataz usando el `PUT /api/usuarios/{id}` que ya existe.
- **[A6] `backend/.../AutenticacionServicio.java:79-104` + `UsuarioServicio.java:117-130,137-168`** — Cambiar o recuperar la contraseña no invalida los tokens existentes. Una sesión robada sigue funcionando tras el cambio. Corregir: al cambiar clave, recorrer `sesiones` y eliminar las entradas de ese `usuarioId`.

### Medios

- **[M1] `datos/Errores.kt:10-24`** — Se ignora el JSON `{"error": "..."}` del backend. Un 400 o 409 muestra un mensaje genérico o “El registro ya existe”, aunque el caso sea “último administrador”, “solicitud ya decidida” o faena inválida. Ocurre en registro, perfil, faena y aprobación. Corregir: leer `errorBody()`, parsear el campo `error` y usarlo como mensaje principal.
- **[M2] `viewmodel/HorasExtraViewModel.kt:151-179` + `backend/.../SolicitudRepositorio.java:111-123`** — Aprobar/rechazar no tiene guard de “en curso” y el `UPDATE` no exige `status = 'PENDIENTE'`. Dos toques o dos administradores pueden decidir la misma solicitud dos veces. Corregir: flag `decidiendo` en el ViewModel y `UPDATE ... WHERE approvalId = ? AND status = 'PENDIENTE'`, verificando filas afectadas.
- **[M3] `ui/view/PanelView.kt:302-339`** — `salida` toma cualquier CHECK_OUT y el estado muestra “Jornada cerrada” aunque la última marca sea una nueva entrada. Con dos pares el panel contradice el contador “Presentes”. Corregir: calcular el estado con la última marca (`marcas.lastOrNull()?.type`), no con la existencia de una salida.
- **[M4] `ui/view/AsistenciaView.kt:380-419`** — Los botones solo se deshabilitan con `guardando`; no usan `puedeEntrar`/`puedeSalir`. Se pueden pulsar sin GPS, sin baliza o fuera de geocerca; el ViewModel bloquea después, pero la UI promete otra cosa. Corregir: `enabled = !guardando && estado.puedeEntrar` (y análogo para salida).
- **[M5] `ui/view/AsistenciaView.kt:306-308` + `viewmodel/AsistenciaViewModel.kt:286-288`** — El aviso dice “La marca quedará en revisión”, pero se guarda con `syncState = SYNCED` y no existe cola de revisión. Corregir: cambiar el texto a “se registrará como ubicación simulada” o agregar un estado real de revisión.
- **[M6] `viewmodel/InicioViewModel.kt:68` + `modelo/Faena.kt:16-23`** — Inicio sustituye una faena inexistente por “Faena Andes” y muestra clima de coordenadas inventadas; Asistencia, en cambio, dice “Faena no configurada”. Corregir: no usar `faenaPorDefecto()` en Inicio; mostrar el mismo estado “no configurada”.
- **[M7] `ui/view/UsuariosView.kt:385-389` + `viewmodel/UsuariosViewModel.kt:207`** — El administrador puede desactivarse a sí mismo si hay otro admin; su token queda inválido y la app sigue mostrando la sesión hasta el siguiente 401. Corregir: ocultar/ignorar la acción cuando `usuario.id == Sesion.usuario?.id`.
- **[M8] `viewmodel/RecuperarViewModel.kt:36-38`** — Al cambiar el correo no se limpia `claveTemporal`; queda visible la clave temporal de la cuenta anterior. Corregir: incluir `claveTemporal = null` en `actualizarCorreo`.
- **[M9] `ui/view/MainContainerView.kt:93-94` + `ui/view/PerfilView.kt:96-105`** — `usuario` se pasa por valor desde `AppNavHost`; tras guardar el perfil, el nombre del encabezado y Gestión siguen mostrando el anterior hasta reiniciar sesión. Corregir: usar `Sesion.usuario ?: usuario` con un `StateFlow`/estado observable, o recomponer el contenedor al guardar.
- **[M10] `util/Baliza.kt:141-177`** — Se acepta cualquier iBeacon, Eddystone o el UUID de laboratorio, sin lista blanca ni umbral de RSSI. Cualquier teléfono emitiendo iBeacon sirve como “baliza”. Corregir: comparar UUID/namespace con el permitido y exigir RSSI mínimo (por ejemplo `>= -75`).
- **[M11] `util/Ubicacion.kt:75-84,149-152` + `viewmodel/AsistenciaViewModel.kt:199-208`** — Se acepta la última ubicación conocida de hasta 120 s y no se filtra por precisión. Con precisión de 500 m se puede “estar dentro” de un radio de 300 m. Corregir: rechazar `accuracy` mayor que una fracción del radio y ubicaciones de más de 30 s, o marcar la lectura como no válida.
- **[M12] `util/Validaciones.kt:138-196` + `backend/.../SolicitudServicio.java:80-88`** — Las horas extra aceptan cualquier fecha, casi 24 h por solicitud y solapamientos; no se cruzan con la asistencia ni con otras solicitudes. Corregir: limitar fecha/horas, rechazar solapamientos y validar que `dateMillis` corresponda a `authorizedStartMillis`.
- **[M13] `res/xml/backup_rules.xml:7-9`, `res/xml/data_extraction_rules.xml:9-10` + `datos/local/AppDatabase.kt:22`** — Las reglas excluyen `smartvolt.db`, pero Room usa `smartvolt_cache.db`. `allowBackup=false` lo mitiga, pero una transferencia de dispositivo podría copiar la caché con coordenadas. Corregir: usar `smartvolt_cache.db` en ambas reglas.
- **[M14] `app/build.gradle.kts:20`** — La URL release por defecto es `https://smartvolt-api.onrender.com/`, pero el servicio del `render.yaml` y el README usan `smartvolt-api-joaquin.onrender.com`. Un `assembleRelease` sin `-PsmartvoltApiUrl` apunta a un host equivocado. Corregir: usar la URL real como default o exigir la propiedad.
- **[M15] Documentación y entrega** — `README.md:184,194` y `docs/api-rest.md:442,445` siguen prometiendo 292 pruebas y 95,35 %/80 % de cobertura, pero la rama solo tiene 12 pruebas. `README.md:83` dice que las marcas se envían “pendientes de sincronización”, pero el código siempre envía `SYNCED`; `README.md:253` invoca `POST /api/demo/seed`, endpoint que ya no existe. Corregir: actualizar README/docs y no afirmar cobertura que no se midió en esta rama.
- **[M16] Estado de Git** — `git status` muestra **40 pruebas eliminadas y un test de backend modificado sin commit**. La reducción de pruebas no está consolidada en la rama. Corregir: commitear la reducción intencional o restaurar los archivos; de lo contrario, un clon de la rama recupera las 292 pruebas y el estado local no coincide con la entrega.
- **[M17] `viewmodel/ReporteViewModel.kt:72-84` + `ui/view/ReporteView.kt:247-250`** — El reporte descarga todo el historial de asistencias/solicitudes del sitio y renderiza todos los días dentro de un `Column` con scroll, no un `LazyColumn`. Con muchos trabajadores/días puede haber jank o OOM. Corregir: filtrar por mes en la consulta o usar `LazyColumn` para el detalle.
- **[M18] `viewmodel/PanelViewModel.kt:59-73` + `ui/view/PanelView.kt:230-235`** — Para CAPATAZ se cargan nombres solo de su cuadrilla, pero las marcas son de toda la faena; los trabajadores de otras cuadrillas aparecen con su ID. Si el panel debe ser de toda la faena, faltan nombres; si debe ser solo de la cuadrilla, faltan marcas. Corregir: alinear ambas fuentes.
- **[M19] `backend/.../controlador/AuthControlador.java:40-52`** — No hay límite de intentos en login, recuperación ni registro. Se puede hacer fuerza bruta, bloquear cuentas reseteando claves o crear cuentas masivamente. Es una carencia esperable en un MVP, pero conviene documentarla o añadir un límite simple.

### Bajos

- **[B1] `util/ReporteCsv.kt:57-59`** — No se neutralizan fórmulas de Excel (`=`, `+`, `-`, `@`) ni comillas. Un nombre de trabajador puede interpretarse como fórmula. Corregir: anteponer `'` a valores que empiecen con esos caracteres.
- **[B2] `ui/view/ReporteView.kt:80,102`** — `csvPendiente` y `pdfPendiente` son `remember`, no `rememberSaveable`; si el usuario rota el teléfono mientras el selector de archivos está abierto, la exportación se pierde silenciosamente. Corregir: conservar el reporte/mes y regenerar al volver, o usar un estado guardable.
- **[B3] `ui/view/ReporteView.kt:89-93,110-114`** — Si `openOutputStream()` devuelve `null`, `runCatching` es exitoso y se muestra “guardado” sin haber escrito nada. Corregir: comprobar que el stream no sea nulo y que `write` termine.
- **[B4] `util/Mapa.kt:7-10`** — Token de Mapbox público embebido en el APK. No es una clave secreta, pero se puede extraer y consumir la cuota. Corregir: moverlo a `BuildConfig`/propiedad y restringirlo en Mapbox.
- **[B5] `util/Sesion.kt:8-9`** — `usuario` y `token` son `var` sin `@Volatile`; se escriben en el hilo principal y se leen desde el interceptor de OkHttp. Corregir: `@Volatile` o un contenedor atómico.
- **[B6] `datos/RepositorioConCache.kt:31-36`** — `usandoCache` es un único `StateFlow` global; dos pantallas concurrentes pueden pisarse el aviso “Mostrando datos guardados”. Corregir: devolver el origen junto con el dato o usar un flag por llamada.
- **[B7] `datos/RepositorioConCache.kt:90-93,110-112`** — El reemplazo de la caché hace `limpiarTodo()` y luego inserta fila por fila sin transacción; una interrupción deja la caché a medias. Corregir: un método `@Transaction` en el DAO que limpie e inserte.
- **[B8] `viewmodel/InicioViewModel.kt:75` + `ui/view/InicioView.kt:199-202`** — El contador de “marcas de hoy” cuenta todo el historial del trabajador. Corregir: filtrar por `Fechas.esHoy(...)`.
- **[B9] `util/ReportePdf.kt:128-133`** — Nombres largos se dibujan sin truncar y pueden solaparse con el total. Corregir: recortar con `ellipsis` o reducir el tamaño según el ancho.
- **[B10] `backend/.../SaludControlador.java:50-65`** — `/api/health/db` es público y revela la ruta del archivo SQLite y el número de usuarios. Corregir: exigir token ADMIN o quitar la ruta.
- **[B11] `backend/.../FaenaServicio.java:48-50`** — Rechaza latitud o longitud exactamente `0`, lo que impide una faena en el ecuador o en el meridiano de Greenwich. Corregir: validar rangos, no el valor cero.
- **[B12] `backend/.../AutorizacionFaenaInterceptor.java:16` + `docs/api-rest.md:57`** — El comentario dice que leer la faena es público, pero `ConfiguracionWeb` exige token también para el GET. No rompe la app, pero el contrato documentado es ambiguo. Corregir: alinear comentario y doc.
- **[B13] Accesibilidad** — `ReporteView.kt:428` usa un ancho fijo de 84 dp para la fecha y `Type.kt` fija tamaños; con fuente grande puede recortarse. `SplashView.kt:54-59` impone 2 s sin opción de saltar y los mensajes de error no se anuncian como región viva. Corregir: `widthIn`, `maxLines`, y `semantics { liveRegion = LiveRegionMode.Polite }` en los avisos.
- **[B14] `ui/view/AsistenciaView.kt:459-500` + `viewmodel/AsistenciaViewModel.kt:288`** — Toda la tarjeta de sincronización es decorativa: como nunca se genera `PENDING_SYNC`, “Al día” siempre es verdadero. Corregir: eliminar la métrica o implementar una cola real; si se mantiene, documentar que la caché es solo de lectura.

## 3. Calidad de las 12 pruebas

| Prueba | Qué cubre | Qué queda sin probar |
|---|---|---|
| `GeocercaTest` (5) | Mismo punto, Santiago–Valparaíso, simetría, 1° de latitud, 1 km al sur. Valida bien la fórmula haversine básica. | Antimeridiano, polos, coordenadas negativas extremas, radio exacto (`<=`), `NaN`/`Infinity`, precisión del GPS. |
| `ReporteMensualTest` (7) | Día completo, entrada sin salida, dos pares el mismo día, extras aprobadas, pendientes que no suman, filtro por mes y formato del CSV. | Salida sin entrada, entrada duplicada, salida anterior a la entrada, turno nocturno, cambio de hora/DST, límites de mes, `dateMillis` incoherente con `authorizedStartMillis`, extras solapadas, trabajador solo con pendientes, PDF, nombres con `;`/saltos/formulas y zonas horarias distintas. |

Riesgo residual: **no hay ninguna prueba de autenticación, sesión, roles, Room/caché, `Servidor`, `Errores`, validaciones, ViewModels, permisos, GPS/BLE ni UI**. Las 12 pruebas cubren solo dos utilidades puras. Además, el README sigue afirmando 292 pruebas y 95,35 % de cobertura, lo que ya no representa esta rama.

Lo que sí está bien: las rutas y DTO de Retrofit coinciden con el backend; los guards de rol están tanto en navegación como en backend; `RepositorioConCache` solo cae a Room ante `IOException` o 5xx —no ante 401/403—; la caché se limpia al login, registro, logout y cambio de servidor; el header `Authorization` se redacta en logs; el PDF cierra el documento en `finally`; el CSV usa BOM y coma decimal.

## 4. Archivos/funciones importantes sin comentarios

1. `datos/local/MapeoLocal.kt` — todos los mapeos `aLocal()/aDominio()`; son críticos para que la caché no mezcle campos.
2. `datos/RepositorioRemoto.kt` — los overrides no explican qué se traduce a `null` ni por qué.
3. `datos/AuthRepository.kt` — los métodos de `AuthRepositoryRemoto` no documentan el `trim` ni el tratamiento de la clave opcional.
4. `datos/RepositorioConCache.kt` — los overrides de listas no explican el reemplazo total de la tabla ni los filtros offline.
5. `viewmodel/UsuariosViewModel.kt` — `actualizarNombre`, `actualizarCorreo`, `actualizarClave`, `seleccionarRol`, `seleccionarCapataz` y `filtrarPorRol`; la regla “solo OBRERO lleva capataz” no está comentada.
6. `viewmodel/CuadrillaViewModel.kt` — `cargar()` no explica que las marcas se piden por faena y los obreros por capataz.
7. `viewmodel/AsistenciaViewModel.kt` — `actualizarPermiso`, `registrarEntrada/Salida`, `descartarMensaje`; falta explicar la relación entre `puedeEntrar`, `entradaAbierta` y el doble par.
8. `viewmodel/RecuperarViewModel.kt`, `PerfilViewModel.kt`, `RegistroViewModel.kt` — los `actualizar*` no documentan qué error/mensaje limpian.
9. `modelo/SolicitudHoraExtra.kt` — `fecha` usa UTC y `estado` cae a `PENDIENTE` si el string no coincide; ambas decisiones necesitan comentario.
10. `ui/view/UsuariosView.kt` — `nombreCapataz` y `FiltroRol`; la lógica de resolución de nombres y el filtro no están explicados.
11. `util/Errores.kt` — el mapeo 401/403/404/409 no indica qué códigos del backend corresponden a cada caso.

## 5. Cinco prioridades de corrección

1. **Cerrar la sesión ante 401**: interceptor/repositorio que limpie `Sesion` y caché, evento observado por `AppNavHost` para volver al login. Es el fallo que más va a aparecer en la demo por las 12 h y los reinicios de Render.
2. **Arreglar el flujo de marcaje**: permitir re-entrada tras una salida, deshabilitar los botones hasta `puedeEntrar/puedeSalir`, y corregir el texto de ubicación simulada.
3. **Asignar capataz a los obreros autorregistrados** con un diálogo pequeño sobre el `PUT /api/usuarios/{id}` existente, y bloquear la auto-desactivación del admin.
4. **Cerrar el perímetro de release**: `usesCleartextTraffic=false` en `main`, rechazar HTTP en release, sacar keystore/credenciales demo del repo y rotar la clave si el repositorio se compartió.
5. **Mejorar integridad y mensajes**: parsear `{"error"}` del backend, proteger la doble decisión de horas extra con un `UPDATE` condicional, corregir la ruta `smartvolt_cache.db` en las reglas de backup y alinear la URL release/docs con el despliegue real.

## 6. Veredicto

El proyecto **sí se puede presentar como MVP académico**: la estructura es simple, el flujo login → marcaje → historial → horas extra → reporte es explicable y las capas están razonablemente separadas. No lo presentaría como sistema real mientras el servidor confíe en el cliente para geocerca/BLE, la app no cierre sesión al expirar el token y el repositorio/APK incluyan HTTP, administrador demo y keystore; ese es el riesgo residual que queda.
