package cl.smartvolt.api.modelo;

/**
 * Respuesta de POST /api/demo/seed con la cantidad de filas cargadas.
 */
public record ResultadoSeed(int asistencias, int solicitudes) {
}
