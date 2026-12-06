package cl.smartvolt.asistencia.datos.local

import android.content.Context
import androidx.room.withTransaction
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.util.Claves
import com.google.gson.Gson

// Carga única de los tres perfiles y la faena inicial en Room.
// No siembra marcas ni solicitudes: el reporte parte vacío de forma intencional.
object SemillaLocal {

    const val ARCHIVO = "seed.json"
    private const val VERSION = 1

    // Respaldo embebido para pruebas y por si el asset no está disponible.
    private val JSON_RESPALDO = """
        {
          "version": 1,
          "faena": {
            "siteId": "FAENA-DEMO-01",
            "name": "Faena Andes",
            "address": "Camino a Farellones km 12, Lo Barnechea",
            "latitude": -33.35,
            "longitude": -70.52,
            "radiusMeters": 300,
            "perimeterVersion": 1,
            "active": true
          },
          "usuarios": [
            {"id":"ADM-001","nombre":"Joaquin Rojas","correo":"joaq.rojasl@duocuc.cl","clave":"admin1234","rol":"ADMIN","faenaId":"FAENA-DEMO-01","capatazId":null},
            {"id":"CAP-001","nombre":"Julian Silva","correo":"capataz@smartvolt.cl","clave":"demo1234","rol":"CAPATAZ","faenaId":"FAENA-DEMO-01","capatazId":null},
            {"id":"OBR-001","nombre":"Valentina Vargas","correo":"obrero@smartvolt.cl","clave":"demo1234","rol":"OBRERO","faenaId":"FAENA-DEMO-01","capatazId":"CAP-001"}
          ]
        }
    """.trimIndent()

    private data class SemillaJson(
        val version: Int = VERSION,
        val faena: FaenaJson? = null,
        val usuarios: List<UsuarioJson> = emptyList()
    )

    private data class FaenaJson(
        val siteId: String,
        val name: String,
        val address: String,
        val latitude: Double,
        val longitude: Double,
        val radiusMeters: Int,
        val perimeterVersion: Int = 1,
        val active: Boolean = true
    )

    private data class UsuarioJson(
        val id: String,
        val nombre: String,
        val correo: String,
        val clave: String,
        val rol: String,
        val faenaId: String,
        val capatazId: String? = null
    )

    private val gson = Gson()

    // Lee el asset una sola vez y siembra usuarios y faena en una transacción.
    suspend fun asegurar(context: Context, db: AppDatabase) {
        if (db.usuarioDao().contar() > 0) return
        val json = runCatching {
            context.assets.open(ARCHIVO).bufferedReader().use { it.readText() }
        }.getOrDefault(JSON_RESPALDO)
        sembrar(db, json)
    }

    // Variante transaccional que usa la base completa. Si ya hay usuarios,
    // no vuelve a sembrar ni duplica correos.
    suspend fun sembrar(db: AppDatabase, json: String = JSON_RESPALDO) {
        db.withTransaction {
            sembrar(db.usuarioDao(), db.faenaDao(), json)
        }
    }

    // Variante usada por las pruebas: recibe los DAO directamente.
    suspend fun sembrar(
        usuarioDao: UsuarioDao,
        faenaDao: FaenaDao,
        json: String = JSON_RESPALDO
    ) {
        if (usuarioDao.contar() > 0) return

        val semilla = gson.fromJson(json, SemillaJson::class.java) ?: return
        if (semilla.version > VERSION) return

        val ahora = System.currentTimeMillis()
        semilla.usuarios.forEach { usuario ->
            if (usuarioDao.buscarPorCorreo(usuario.correo) != null) return@forEach
            usuarioDao.guardar(
                UsuarioLocal(
                    id = usuario.id,
                    nombre = usuario.nombre,
                    correo = usuario.correo.trim(),
                    claveHash = Claves.hash(usuario.clave),
                    rol = runCatching { Rol.valueOf(usuario.rol) }
                        .getOrDefault(Rol.OBRERO)
                        .name,
                    faenaId = usuario.faenaId,
                    capatazId = usuario.capatazId,
                    activo = true,
                    creadoMillis = ahora
                )
            )
        }

        val faena = semilla.faena
        if (faena != null && faenaDao.contar() == 0) {
            faenaDao.guardar(
                FaenaLocal(
                    siteId = faena.siteId,
                    name = faena.name,
                    address = faena.address,
                    latitude = faena.latitude,
                    longitude = faena.longitude,
                    radiusMeters = faena.radiusMeters,
                    perimeterVersion = faena.perimeterVersion,
                    active = faena.active
                )
            )
        }
    }
}
