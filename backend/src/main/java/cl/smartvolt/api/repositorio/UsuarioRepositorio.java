package cl.smartvolt.api.repositorio;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import cl.smartvolt.api.modelo.Rol;
import cl.smartvolt.api.modelo.Usuario;
import cl.smartvolt.api.modelo.UsuarioCuenta;

/**
 * Acceso a la tabla usuarios con JdbcTemplate.
 */
@Repository
public class UsuarioRepositorio {

    private static final String COLUMNAS =
            "id, nombre, correo, claveHash, rol, faenaId, capatazId, activo, creadoMillis";

    private static final RowMapper<UsuarioCuenta> MAPEADOR = (rs, fila) -> new UsuarioCuenta(
            rs.getString("id"),
            rs.getString("nombre"),
            rs.getString("correo"),
            rs.getString("claveHash"),
            Rol.valueOf(rs.getString("rol")),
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
     * Busca una cuenta por id, incluyendo las inactivas.
     */
    public Optional<UsuarioCuenta> buscarPorId(String id) {
        return jdbc.query(
                "SELECT " + COLUMNAS + " FROM usuarios WHERE id = ?",
                MAPEADOR,
                id
        ).stream().findFirst();
    }

    /**
     * Busca por correo. El servicio lo normaliza antes de llamar aca.
     */
    public Optional<UsuarioCuenta> buscarPorCorreo(String correo) {
        return jdbc.query(
                "SELECT " + COLUMNAS + " FROM usuarios WHERE correo = ?",
                MAPEADOR,
                correo
        ).stream().findFirst();
    }

    /**
     * Filtro dinamico de usuarios: agrega rol y capataz solo si vienen.
     */
    public List<Usuario> listar(String rol, String capatazId) {
        StringBuilder sql = new StringBuilder("SELECT " + COLUMNAS + " FROM usuarios WHERE 1 = 1");
        List<Object> argumentos = new ArrayList<>();

        if (rol != null) {
            sql.append(" AND rol = ?");
            argumentos.add(rol);
        }
        if (capatazId != null) {
            sql.append(" AND capatazId = ?");
            argumentos.add(capatazId);
        }
        sql.append(" ORDER BY nombre");

        return jdbc.query(sql.toString(), MAPEADOR, argumentos.toArray())
                .stream()
                .map(UsuarioCuenta::aUsuario)
                .toList();
    }

    /**
     * Devuelve solo los OBRERO que dependen del capataz indicado.
     */
    public List<Usuario> listarCuadrilla(String capatazId) {
        return jdbc.query(
                "SELECT " + COLUMNAS + " FROM usuarios WHERE rol = 'OBRERO' AND capatazId = ? "
                        + "ORDER BY nombre",
                MAPEADOR,
                capatazId
        ).stream()
                .map(UsuarioCuenta::aUsuario)
                .toList();
    }

    /**
     * Cuenta los ADMIN activos para no dejar la API sin administrador.
     */
    public int contarAdminsActivos() {
        Integer cantidad = jdbc.queryForObject(
                "SELECT COUNT(*) FROM usuarios WHERE rol = 'ADMIN' AND activo = 1",
                Integer.class);
        return cantidad == null ? 0 : cantidad;
    }

    /**
     * Inserta una cuenta nueva; el correo tiene UNIQUE en la tabla.
     */
    public void insertar(UsuarioCuenta usuario) {
        jdbc.update("""
                INSERT INTO usuarios
                    (id, nombre, correo, claveHash, rol, faenaId, capatazId, activo, creadoMillis)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                usuario.id(),
                usuario.nombre(),
                usuario.correo(),
                usuario.claveHash(),
                usuario.rol().name(),
                usuario.faenaId(),
                usuario.capatazId(),
                usuario.activo() ? 1 : 0,
                usuario.creadoMillis()
        );
    }

    /**
     * Actualiza todos los campos editables de una cuenta por su id.
     */
    public void actualizar(UsuarioCuenta usuario) {
        jdbc.update("""
                UPDATE usuarios SET
                    nombre = ?,
                    correo = ?,
                    claveHash = ?,
                    rol = ?,
                    faenaId = ?,
                    capatazId = ?,
                    activo = ?
                WHERE id = ?
                """,
                usuario.nombre(),
                usuario.correo(),
                usuario.claveHash(),
                usuario.rol().name(),
                usuario.faenaId(),
                usuario.capatazId(),
                usuario.activo() ? 1 : 0,
                usuario.id()
        );
    }
}
