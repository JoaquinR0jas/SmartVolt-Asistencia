package cl.smartvolt.api.repositorio.usuario;

import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import cl.smartvolt.api.modelo.usuario.Usuario;

/**
 * Acceso a la tabla usuarios saneados.
 *
 * La tabla no tiene columna para claves ni hashes: el backend solo necesita
 * los datos visibles del perfil. Las claves viven en Room, en el telefono.
 */
@Repository
public class UsuarioRepositorio {

    private static final RowMapper<Usuario> MAPEADOR = (rs, fila) -> new Usuario(
            rs.getString("id"),
            rs.getString("nombre"),
            rs.getString("correo"),
            rs.getString("rol"),
            rs.getString("faenaId"),
            rs.getString("capatazId"),
            rs.getInt("activo") == 1,
            rs.getLong("creadoMillis")
    );

    private final JdbcTemplate jdbc;

    public UsuarioRepositorio(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Lista todos los usuarios en orden estable: primero por rol, luego por
     * nombre y finalmente por id. Es el orden que se ve en /api/usuarios.
     */
    public List<Usuario> listar() {
        return listar(500);
    }

    /**
     * Igual que listar(), pero con un tope para no devolver una lista sin
     * limite cuando la base crece.
     */
    public List<Usuario> listar(int limite) {
        return jdbc.query("""
                SELECT id, nombre, correo, rol, faenaId, capatazId, activo, creadoMillis
                FROM usuarios
                ORDER BY rol, nombre, id
                LIMIT ?
                """, MAPEADOR, limite);
    }

    /**
     * Inserta o actualiza un usuario por id. Es idempotente: reenviar el mismo
     * perfil no duplica filas y actualiza los datos saneados si cambiaron.
     */
    public int guardar(Usuario usuario) {
        return jdbc.update("""
                INSERT INTO usuarios
                    (id, nombre, correo, rol, faenaId, capatazId, activo, creadoMillis)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                    nombre = excluded.nombre,
                    correo = excluded.correo,
                    rol = excluded.rol,
                    faenaId = excluded.faenaId,
                    capatazId = excluded.capatazId,
                    activo = excluded.activo,
                    creadoMillis = excluded.creadoMillis
                """,
                usuario.id(),
                usuario.nombre(),
                usuario.correo(),
                usuario.rol(),
                usuario.faenaId(),
                usuario.capatazId(),
                usuario.activo() ? 1 : 0,
                usuario.creadoMillis()
        );
    }

    /**
     * Inserta el perfil demo solo si no existe. Se usa al arrancar para que la
     * lista no aparezca vacia antes de la primera sincronizacion de la app.
     */
    public int sembrarSiNoExiste(Usuario usuario) {
        return jdbc.update("""
                INSERT OR IGNORE INTO usuarios
                    (id, nombre, correo, rol, faenaId, capatazId, activo, creadoMillis)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """,
                usuario.id(),
                usuario.nombre(),
                usuario.correo(),
                usuario.rol(),
                usuario.faenaId(),
                usuario.capatazId(),
                usuario.activo() ? 1 : 0,
                usuario.creadoMillis()
        );
    }

    public void borrarTodos() {
        jdbc.update("DELETE FROM usuarios");
    }

    public int contar() {
        Integer cantidad = jdbc.queryForObject("SELECT COUNT(*) FROM usuarios", Integer.class);
        return cantidad == null ? 0 : cantidad;
    }
}
