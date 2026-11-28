package cl.smartvolt.asistencia.datos

import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Faena
import cl.smartvolt.asistencia.modelo.SolicitudHoraExtra

// Contrato de datos de la app. Los ViewModels dependen de esta interfaz y no de
// Retrofit, así las pruebas pueden inyectar un mock con MockK.
interface Repositorio {

    suspend fun obtenerFaena(siteId: String): Faena?

    suspend fun guardarFaena(faena: Faena): Faena

    suspend fun listarAsistencias(siteId: String?, workerId: String?): List<Asistencia>

    suspend fun guardarAsistencia(asistencia: Asistencia): Asistencia

    suspend fun listarSolicitudes(siteId: String?, workerId: String?): List<SolicitudHoraExtra>

    suspend fun crearSolicitud(solicitud: SolicitudHoraExtra): SolicitudHoraExtra

    suspend fun decidirSolicitud(
        approvalId: String,
        estado: String,
        approverId: String,
        nota: String?
    ): SolicitudHoraExtra
}
