package cl.smartvolt.api.repositorio.faena;

import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import cl.smartvolt.api.modelo.faena.Faena;

/**
 * Acceso a la tabla faenas con JdbcTemplate.
 */
@Repository
public class FaenaRepositorio {

    private static final RowMapper<Faena> MAPEADOR = (rs, fila) -> new Faena(
            rs.getString("siteId"),
            rs.getString("name"),
            rs.getString("address"),
            rs.getDouble("latitude"),
            rs.getDouble("longitude"),
            rs.getInt("radiusMeters"),
            rs.getInt("perimeterVersion"),
            rs.getInt("active") == 1
    );

    private final JdbcTemplate jdbc;

    public FaenaRepositorio(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Busca una faena por siteId. Si no esta, devuelve Optional.empty.
     */
    public Optional<Faena> buscar(String siteId) {
        return jdbc.query(
                "SELECT siteId, name, address, latitude, longitude, radiusMeters, perimeterVersion, active "
                        + "FROM faenas WHERE siteId = ?",
                MAPEADOR,
                siteId
        ).stream().findFirst();
    }

    /**
     * UPSERT de SQLite: inserta la faena y, si el siteId ya existe, actualiza
     * todas sus columnas. La regla de que la version no baje se valida antes en
     * FaenaServicio, no aca.
     */
    public void guardar(Faena faena) {
        jdbc.update("""
                INSERT INTO faenas
                    (siteId, name, address, latitude, longitude, radiusMeters, perimeterVersion, active)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(siteId) DO UPDATE SET
                    name = excluded.name,
                    address = excluded.address,
                    latitude = excluded.latitude,
                    longitude = excluded.longitude,
                    radiusMeters = excluded.radiusMeters,
                    perimeterVersion = excluded.perimeterVersion,
                    active = excluded.active
                """,
                faena.siteId(),
                faena.name(),
                faena.address(),
                faena.latitude(),
                faena.longitude(),
                faena.radiusMeters(),
                faena.perimeterVersion(),
                faena.active() ? 1 : 0
        );
    }

    /**
     * UPSERT atomico que solo actualiza si la version entrante no es menor a la
     * guardada. Evita que dos PUT concurrentes dejen una version vieja despues
     * de una nueva. Devuelve 1 si inserto/actualizo y 0 si la version quedo
     * atras (el servicio responde 409).
     */
    public int guardarSiVersionNoBaja(Faena faena) {
        return jdbc.update("""
                INSERT INTO faenas
                    (siteId, name, address, latitude, longitude, radiusMeters, perimeterVersion, active)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(siteId) DO UPDATE SET
                    name = excluded.name,
                    address = excluded.address,
                    latitude = excluded.latitude,
                    longitude = excluded.longitude,
                    radiusMeters = excluded.radiusMeters,
                    perimeterVersion = excluded.perimeterVersion,
                    active = excluded.active
                WHERE excluded.perimeterVersion >= faenas.perimeterVersion
                """,
                faena.siteId(),
                faena.name(),
                faena.address(),
                faena.latitude(),
                faena.longitude(),
                faena.radiusMeters(),
                faena.perimeterVersion(),
                faena.active() ? 1 : 0
        );
    }
}
