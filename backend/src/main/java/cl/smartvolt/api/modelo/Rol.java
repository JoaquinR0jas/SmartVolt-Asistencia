package cl.smartvolt.api.modelo;

/**
 * Roles permitidos. El nombre se serializa tal cual en el JSON
 * (ADMIN, SUPERVISOR, CAPATAZ, OBRERO).
 *
 * SUPERVISOR es de solo lectura: puede ver usuarios, panel y reporte, pero no
 * crear ni editar usuarios ni la faena.
 */
public enum Rol {
    ADMIN,
    SUPERVISOR,
    CAPATAZ,
    OBRERO
}
