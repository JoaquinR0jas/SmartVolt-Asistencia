package cl.smartvolt.api.error;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Traduce las excepciones a un JSON simple: {"error": "..."}.
 * Asi la app Android siempre puede leer el mismo campo.
 */
@RestControllerAdvice
public class ManejadorErrores {

    private static final Logger log = LoggerFactory.getLogger(ManejadorErrores.class);

    /**
     * Datos invalidos del cuerpo o de los parametros: 400.
     */
    @ExceptionHandler(DatosInvalidos.class)
    public ResponseEntity<Map<String, String>> datosInvalidos(DatosInvalidos ex) {
        return respuesta(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    /**
     * El recurso pedido no existe: 404.
     */
    @ExceptionHandler(RecursoNoEncontrado.class)
    public ResponseEntity<Map<String, String>> noEncontrado(RecursoNoEncontrado ex) {
        return respuesta(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    /**
     * Choque de reglas de negocio, por ejemplo un duplicado: 409.
     */
    @ExceptionHandler(Conflicto.class)
    public ResponseEntity<Map<String, String>> conflicto(Conflicto ex) {
        return respuesta(HttpStatus.CONFLICT, ex.getMessage());
    }

    /**
     * El JSON no se pudo leer o no cumple el formato esperado: 400.
     */
    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentNotValidException.class})
    public ResponseEntity<Map<String, String>> cuerpoInvalido(Exception ex) {
        return respuesta(HttpStatus.BAD_REQUEST, "El cuerpo de la peticion no es valido");
    }

    /**
     * La URL no corresponde a ninguna ruta de la API: 404.
     */
    @ExceptionHandler({NoHandlerFoundException.class, NoResourceFoundException.class})
    public ResponseEntity<Map<String, String>> rutaNoEncontrada(Exception ex) {
        return respuesta(HttpStatus.NOT_FOUND, "La ruta no existe");
    }

    /**
     * La ruta existe pero ese metodo HTTP no: 405.
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Map<String, String>> metodoNoPermitido(
            HttpRequestMethodNotSupportedException ex) {
        return respuesta(HttpStatus.METHOD_NOT_ALLOWED, "Metodo no permitido");
    }

    /**
     * Un parametro de la URL no tiene el tipo esperado (por ejemplo limit=abc):
     * 400 en vez de 500.
     */
    @ExceptionHandler({MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class})
    public ResponseEntity<Map<String, String>> parametroInvalido(Exception ex) {
        return respuesta(HttpStatus.BAD_REQUEST, "Un parametro de la peticion no es valido");
    }

    /**
     * Se mando un Content-Type que la API no acepta: 415.
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<Map<String, String>> contenidoNoSoportado(
            HttpMediaTypeNotSupportedException ex) {
        return respuesta(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Tipo de contenido no soportado");
    }

    /**
     * El cliente pide un formato de respuesta que la API no produce: 406.
     */
    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public ResponseEntity<Map<String, String>> respuestaNoSoportada(
            HttpMediaTypeNotAcceptableException ex) {
        return respuesta(HttpStatus.NOT_ACCEPTABLE, "Tipo de respuesta no soportado");
    }

    /**
     * Choque de UNIQUE o clave primaria en SQLite: 409.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> datoRepetido(DataIntegrityViolationException ex) {
        return respuesta(HttpStatus.CONFLICT, "El id ya esta registrado");
    }

    /**
     * Cualquier error no previsto: se registra y se responde 500 sin detalles.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> errorInterno(Exception ex) {
        log.error("Error interno no controlado", ex);
        return respuesta(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno del servidor");
    }

    /**
     * Todos los errores salen con la misma forma: {"error": "..."}.
     */
    private ResponseEntity<Map<String, String>> respuesta(HttpStatus estado, String mensaje) {
        return ResponseEntity.status(estado).body(Map.of("error", mensaje));
    }
}
