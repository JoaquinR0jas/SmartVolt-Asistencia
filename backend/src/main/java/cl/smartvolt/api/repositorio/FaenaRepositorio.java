package cl.smartvolt.api.repositorio;

import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import cl.smartvolt.api.modelo.Faena;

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

    public Optional<Faena> buscar(String siteId) {
        return jdbc.query(
                "SELECT siteId, name, address, latitude, longitude, radiusMeters, perimeterVersion, active "
                        + "FROM faenas WHERE siteId = ?",
                MAPEADOR,
                siteId
        ).stream().findFirst();
    }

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
}
