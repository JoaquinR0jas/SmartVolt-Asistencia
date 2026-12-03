package cl.smartvolt.asistencia.viewmodel

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import cl.smartvolt.asistencia.MainDispatcherRule
import cl.smartvolt.asistencia.datos.Repositorio
import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Faena
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.modelo.Usuario
import cl.smartvolt.asistencia.util.Baliza
import cl.smartvolt.asistencia.util.EstadoBaliza
import cl.smartvolt.asistencia.util.EstadoPermiso
import cl.smartvolt.asistencia.util.EstadoUbicacion
import cl.smartvolt.asistencia.util.Notificacion
import cl.smartvolt.asistencia.util.ResultadoBaliza
import cl.smartvolt.asistencia.util.ResultadoUbicacion
import cl.smartvolt.asistencia.util.Sesion
import cl.smartvolt.asistencia.util.Ubicacion
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Pruebas de la verificación de presencia y del registro de marcas.
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AsistenciaViewModelTest {

    @get:Rule
    val reglaDespachador = MainDispatcherRule()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val repositorio = mockk<Repositorio>()
    private val ubicacion = mockk<Ubicacion>()
    private val baliza = mockk<Baliza>()
    private val notificacion = mockk<Notificacion>(relaxed = true)

    private val faena = Faena(
        siteId = "FAENA-DEMO-01",
        name = "Faena Andes",
        address = "Camino a Farellones",
        latitude = -33.35,
        longitude = -70.52,
        radiusMeters = 300
    )
    private val lectura = ResultadoUbicacion(
        estado = EstadoUbicacion.LISTA,
        latitude = -33.35,
        longitude = -70.52,
        accuracyMeters = 4f,
        capturadaMillis = 1793865600000,
        simulada = false
    )
    private val escaneo = ResultadoBaliza(
        estado = EstadoBaliza.ENCONTRADA,
        beaconId = "BEACON-01",
        rssi = -60,
        formato = "iBeacon",
        major = 1,
        minor = 2
    )

    @Before
    fun iniciarSesion() {
        Sesion.iniciar(
            Usuario(
                id = "OBR-1",
                nombre = "Camila Rojas",
                correo = "camila@smartvolt.cl",
                rol = Rol.OBRERO,
                faenaId = "FAENA-DEMO-01"
            ),
            "token"
        )
    }

    @After
    fun cerrarSesion() {
        Sesion.cerrar()
    }

    private fun prepararCarga(marcas: List<Asistencia> = emptyList()) {
        coEvery { repositorio.obtenerFaena("FAENA-DEMO-01") } returns faena
        coEvery { repositorio.listarAsistencias(null, "OBR-1") } returns marcas
    }

    private fun crear(): AsistenciaViewModel =
        AsistenciaViewModel(app, repositorio, ubicacion, baliza, notificacion)

    @Test
    fun `carga la faena y cuenta las marcas pendientes`() = runTest {
        prepararCarga(
            listOf(
                Asistencia(
                    "A-1", "OBR-1", "FAENA-DEMO-01", 1000, Asistencia.TYPE_CHECK_IN,
                    syncState = Asistencia.PENDING_SYNC
                )
            )
        )

        val viewModel = crear()
        advanceUntilIdle()

        val estado = viewModel.uiState.value
        assertFalse(estado.cargando)
        assertEquals(faena, estado.faena)
        assertEquals(1, estado.pendientes)
        assertNull(estado.error)
    }

    @Test
    fun `un error de carga queda en el estado`() = runTest {
        coEvery { repositorio.obtenerFaena(any()) } throws IOException("sin red")

        val viewModel = crear()
        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.cargando)
    }

    @Test
    fun `actualizar permiso cubre concedido denegado y bloqueado`() = runTest {
        prepararCarga()
        val viewModel = crear()
        advanceUntilIdle()

        viewModel.actualizarPermiso(concedido = true, bloqueado = false)
        assertEquals(EstadoPermiso.CONCEDIDO, viewModel.uiState.value.permiso)

        viewModel.actualizarPermiso(concedido = false, bloqueado = true)
        assertEquals(EstadoPermiso.BLOQUEADO, viewModel.uiState.value.permiso)

        viewModel.actualizarPermiso(concedido = false, bloqueado = false)
        assertEquals(EstadoPermiso.DENEGADO, viewModel.uiState.value.permiso)
    }

    @Test
    fun `verificar sin coordenadas deja la distancia en null`() = runTest {
        prepararCarga()
        coEvery { ubicacion.obtener() } returns lectura.copy(latitude = null)
        coEvery { baliza.escanear() } returns escaneo
        val viewModel = crear()
        advanceUntilIdle()

        viewModel.verificar()
        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.ubicacion)
        assertNull(viewModel.uiState.value.distanciaMetros)
    }

    @Test
    fun `verificar sin faena la deja sin configurar`() = runTest {
        coEvery { repositorio.obtenerFaena(any()) } returns null
        coEvery { repositorio.listarAsistencias(any(), any()) } returns emptyList()
        coEvery { ubicacion.obtener() } returns lectura
        coEvery { baliza.escanear() } returns escaneo
        val viewModel = crear()
        advanceUntilIdle()

        viewModel.verificar()
        advanceUntilIdle()

        val estado = viewModel.uiState.value
        assertNull(estado.faena)
        assertNull(estado.distanciaMetros)
        assertFalse(estado.puedeRegistrar)
    }

    @Test
    fun `verificar calcula la distancia dentro de la faena`() = runTest {
        prepararCarga()
        coEvery { ubicacion.obtener() } returns lectura
        coEvery { baliza.escanear() } returns escaneo
        val viewModel = crear()
        advanceUntilIdle()

        viewModel.verificar()
        advanceUntilIdle()

        val estado = viewModel.uiState.value
        assertFalse(estado.verificando)
        assertEquals(0.0, estado.distanciaMetros ?: 99.0, 1.0)
        assertTrue(estado.puedeRegistrar)
        assertTrue(estado.puedeEntrar)
        assertFalse(estado.puedeSalir)
        assertEquals(EstadoPermiso.CONCEDIDO, estado.permiso)
    }

    @Test
    fun `si falta permiso de ubicacion el estado queda denegado`() = runTest {
        prepararCarga()
        coEvery { ubicacion.obtener() } returns ResultadoUbicacion(EstadoUbicacion.SIN_PERMISO)
        coEvery { baliza.escanear() } returns ResultadoBaliza(EstadoBaliza.SIN_PERMISO)
        val viewModel = crear()
        advanceUntilIdle()

        viewModel.verificar()
        advanceUntilIdle()

        assertEquals(EstadoPermiso.DENEGADO, viewModel.uiState.value.permiso)
        assertNull(viewModel.uiState.value.distanciaMetros)
        assertFalse(viewModel.uiState.value.puedeRegistrar)
    }

    @Test
    fun `si la verificacion falla se muestra el mensaje`() = runTest {
        coEvery { repositorio.obtenerFaena(any()) } returns faena
        coEvery { repositorio.listarAsistencias(any(), any()) } returns emptyList()
        coEvery { ubicacion.obtener() } returns lectura
        coEvery { baliza.escanear() } returns escaneo
        val viewModel = crear()
        advanceUntilIdle()
        coEvery { repositorio.obtenerFaena(any()) } throws IOException("sin red")
        advanceUntilIdle()

        viewModel.verificar()
        advanceUntilIdle()

        val estado = viewModel.uiState.value
        assertEquals("No se pudo verificar la presencia. Intenta de nuevo.", estado.mensaje)
        assertNotNull(estado.error)
        assertFalse(estado.verificando)
    }

    @Test
    fun `registrar entrada guarda la marca y notifica`() = runTest {
        prepararCarga()
        coEvery { ubicacion.obtener() } returns lectura
        coEvery { baliza.escanear() } returns escaneo
        coEvery { repositorio.guardarAsistencia(any()) } answers { firstArg() }
        every { notificacion.avisarEntrada() } just runs
        val viewModel = crear()
        advanceUntilIdle()
        viewModel.verificar()
        advanceUntilIdle()

        viewModel.registrarEntrada()
        advanceUntilIdle()

        val estado = viewModel.uiState.value
        assertNotNull(estado.ultimaMarca)
        assertTrue(estado.mensaje.orEmpty().contains("Entrada registrada"))
        assertFalse(estado.guardando)
        coVerify(exactly = 1) { repositorio.guardarAsistencia(any()) }
        coVerify(exactly = 1) { notificacion.avisarEntrada() }
    }

    @Test
    fun `registrar salida guarda la marca y notifica`() = runTest {
        val hoy = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        prepararCarga(
            listOf(
                Asistencia(
                    "A-1", "OBR-1", "FAENA-DEMO-01", hoy + 1000,
                    Asistencia.TYPE_CHECK_IN
                )
            )
        )
        coEvery { ubicacion.obtener() } returns lectura
        coEvery { baliza.escanear() } returns escaneo
        coEvery { repositorio.guardarAsistencia(any()) } answers { firstArg() }
        every { notificacion.avisarSalida() } just runs
        val viewModel = crear()
        advanceUntilIdle()
        viewModel.verificar()
        advanceUntilIdle()

        viewModel.registrarSalida()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.mensaje.orEmpty().contains("Salida registrada"))
        coVerify(exactly = 1) { notificacion.avisarSalida() }
    }

    @Test
    fun `no permite dos entradas el mismo dia`() = runTest {
        val hoy = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        prepararCarga(
            listOf(
                Asistencia(
                    "A-1", "OBR-1", "FAENA-DEMO-01", hoy + 1000,
                    Asistencia.TYPE_CHECK_IN
                )
            )
        )
        val viewModel = crear()
        advanceUntilIdle()

        viewModel.registrarEntrada()
        advanceUntilIdle()

        assertEquals("Ya registraste tu entrada hoy.", viewModel.uiState.value.mensaje)
        coVerify(exactly = 0) { repositorio.guardarAsistencia(any()) }
    }

    @Test
    fun `no permite salida sin entrada abierta`() = runTest {
        prepararCarga()
        val viewModel = crear()
        advanceUntilIdle()

        viewModel.registrarSalida()
        advanceUntilIdle()

        assertEquals(
            "No hay una entrada abierta para registrar la salida.",
            viewModel.uiState.value.mensaje
        )
    }

    @Test
    fun `sin ubicacion verificada explica el motivo`() = runTest {
        prepararCarga()
        val viewModel = crear()
        advanceUntilIdle()

        viewModel.registrarEntrada()
        advanceUntilIdle()

        assertEquals(
            "Primero verifica la presencia: se necesita una lectura de ubicación.",
            viewModel.uiState.value.mensaje
        )
    }

    @Test
    fun `sin baliza detectada explica el motivo`() = runTest {
        prepararCarga()
        coEvery { ubicacion.obtener() } returns lectura
        coEvery { baliza.escanear() } returns ResultadoBaliza(EstadoBaliza.NO_ENCONTRADA)
        val viewModel = crear()
        advanceUntilIdle()
        viewModel.verificar()
        advanceUntilIdle()

        viewModel.registrarEntrada()
        advanceUntilIdle()

        assertEquals(
            "Primero verifica la presencia: se necesita detectar la baliza.",
            viewModel.uiState.value.mensaje
        )
    }

    @Test
    fun `fuera del radio no permite registrar`() = runTest {
        val faenaChica = faena.copy(radiusMeters = 10)
        coEvery { repositorio.obtenerFaena(any()) } returns faenaChica
        coEvery { repositorio.listarAsistencias(any(), any()) } returns emptyList()
        coEvery { ubicacion.obtener() } returns lectura.copy(latitude = -33.36, longitude = -70.53)
        coEvery { baliza.escanear() } returns escaneo
        val viewModel = crear()
        advanceUntilIdle()
        viewModel.verificar()
        advanceUntilIdle()

        viewModel.registrarEntrada()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.mensaje.orEmpty().contains("No puedes registrar"))
        coVerify(exactly = 0) { repositorio.guardarAsistencia(any()) }
    }

    @Test
    fun `si falla el guardado de la marca se muestra el error real`() = runTest {
        prepararCarga()
        coEvery { ubicacion.obtener() } returns lectura
        coEvery { baliza.escanear() } returns escaneo
        coEvery { repositorio.guardarAsistencia(any()) } throws IOException("sin red")
        val viewModel = crear()
        advanceUntilIdle()
        viewModel.verificar()
        advanceUntilIdle()

        viewModel.registrarEntrada()
        advanceUntilIdle()

        // El mensaje de éxito queda vacío y el error va a la tarjeta roja.
        assertNull(viewModel.uiState.value.mensaje)
        assertNotNull(viewModel.uiState.value.error)
        assertTrue(viewModel.uiState.value.error.orEmpty().contains("No se pudo conectar"))
    }

    @Test
    fun `la marca guardada queda sincronizada`() = runTest {
        prepararCarga()
        coEvery { ubicacion.obtener() } returns lectura
        coEvery { baliza.escanear() } returns escaneo
        val guardadas = mutableListOf<Asistencia>()
        coEvery { repositorio.guardarAsistencia(any()) } answers {
            guardadas += firstArg<Asistencia>()
            firstArg()
        }
        every { notificacion.avisarEntrada() } just runs
        val viewModel = crear()
        advanceUntilIdle()
        viewModel.verificar()
        advanceUntilIdle()

        viewModel.registrarEntrada()
        advanceUntilIdle()

        assertEquals(Asistencia.SYNCED, guardadas.single().syncState)
        assertEquals(0, viewModel.uiState.value.pendientes)
    }

    @Test
    fun `descartar mensaje lo deja vacio`() = runTest {
        prepararCarga()
        val viewModel = crear()
        advanceUntilIdle()
        viewModel.registrarSalida()
        advanceUntilIdle()

        viewModel.descartarMensaje()

        assertNull(viewModel.uiState.value.mensaje)
    }

    @Test
    fun `el estado calcula los mensajes de ubicacion y baliza`() {
        val base = AsistenciaUiState(faena = faena)

        assertEquals("Aún no se ha verificado la ubicación.", base.mensajeUbicacion)
        assertEquals("Aún no se ha escaneado la baliza.", base.mensajeBaliza)

        val lista = base.copy(
            ubicacion = lectura,
            baliza = escaneo,
            distanciaMetros = 20.0
        )
        assertTrue(lista.mensajeUbicacion.contains("Estás dentro de Faena Andes"))
        assertTrue(lista.mensajeBaliza.contains("Baliza detectada"))

        val sinPrecision = lista.copy(ubicacion = lectura.copy(accuracyMeters = null))
        assertTrue(sinPrecision.mensajeUbicacion.contains("Ubicación lista."))

        val sinDistancia = lista.copy(distanciaMetros = null)
        assertTrue(sinDistancia.mensajeUbicacion.contains("Sin referencia de la faena"))

        val fuera = lista.copy(distanciaMetros = 500.0)
        assertTrue(fuera.mensajeUbicacion.contains("Estás fuera de Faena Andes"))

        val errores = EstadoUbicacion.entries.map {
            base.copy(ubicacion = ResultadoUbicacion(it)).mensajeUbicacion
        }
        assertEquals(6, errores.distinct().size)
        assertTrue(errores.any { it.contains("permiso de ubicación") })
        assertTrue(errores.any { it.contains("apagada") })
        assertTrue(errores.any { it.contains("GPS a tiempo") })
        assertTrue(errores.any { it.contains("no está disponible") })
        assertTrue(errores.any { it.contains("error al leer") })
    }

    @Test
    fun `el estado calcula los mensajes de todos los estados de baliza`() {
        val base = AsistenciaUiState(faena = faena)
        val mensajes = EstadoBaliza.entries.map {
            base.copy(baliza = ResultadoBaliza(it, rssi = -55)).mensajeBaliza
        }

        assertEquals(7, mensajes.distinct().size)
        assertTrue(mensajes.any { it.contains("señal -55") })
        assertTrue(mensajes.any { it.contains("No se detectó") })
        assertTrue(mensajes.any { it.contains("permiso de Bluetooth") })
        assertTrue(mensajes.any { it.contains("Bluetooth está apagado") })
        assertTrue(mensajes.any { it.contains("no soporta") })
        assertTrue(mensajes.any { it.contains("no terminó a tiempo") })
        assertTrue(mensajes.any { it.contains("error al escanear") })
    }

    @Test
    fun `con entrada abierta solo se puede salir`() {
        val estado = AsistenciaUiState(
            faena = faena,
            ubicacion = lectura,
            baliza = escaneo,
            jornada = cl.smartvolt.asistencia.util.Jornada(entrada = 1000L, entradaAbierta = true)
        )

        assertTrue(estado.puedeRegistrar)
        assertFalse(estado.puedeEntrar)
        assertTrue(estado.puedeSalir)
    }

    @Test
    fun `la baliza sin rssi muestra cero`() {
        val estado = AsistenciaUiState(
            faena = faena,
            baliza = escaneo.copy(rssi = null)
        )

        assertTrue(estado.mensajeBaliza.contains("señal 0"))
    }

    @Test
    fun `el estado sin distancia se considera dentro de la faena`() {
        val estado = AsistenciaUiState(
            faena = faena,
            ubicacion = lectura,
            baliza = escaneo,
            distanciaMetros = null
        )

        assertTrue(estado.dentroDeFaena)
        assertTrue(estado.puedeRegistrar)
    }
}
