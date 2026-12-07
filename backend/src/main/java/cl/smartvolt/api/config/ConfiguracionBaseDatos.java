package cl.smartvolt.api.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteDataSource;

/**
 * Configura SQLite sin JPA.
 * Si la ruta configurada no se puede escribir, usa /tmp para no romper la API.
 */
@Configuration
public class ConfiguracionBaseDatos {

    private static final Logger log = LoggerFactory.getLogger(ConfiguracionBaseDatos.class);

    /**
     * Crea el DataSource de SQLite. Antes revisa que la ruta se pueda escribir
     * y, si no, usa el plan B de /tmp.
     */
    @Bean
    public DataSource dataSource(@Value("${smartvolt.db-path}") String rutaBase) throws IOException {
        String ruta = rutaBase == null || rutaBase.isBlank()
                ? "/tmp/smartvolt.db"
                : rutaBase;
        Path archivo = resolverRutaEscribible(Path.of(ruta).toAbsolutePath());

        SQLiteConfig configuracion = new SQLiteConfig();
        configuracion.setBusyTimeout(5000);
        configuracion.enforceForeignKeys(true);
        configuracion.setSynchronous(SQLiteConfig.SynchronousMode.NORMAL);
        // WAL permite que las lecturas de las vistas no esperen a una escritura
        // de sincronizacion. La app es local-first, pero el backend recibe
        // lotes y consultas al mismo tiempo.
        configuracion.setJournalMode(SQLiteConfig.JournalMode.WAL);

        SQLiteDataSource dataSource = new SQLiteDataSource(configuracion);
        dataSource.setUrl("jdbc:sqlite:" + archivo);
        return dataSource;
    }

    /**
     * Prueba crear la carpeta y el archivo. Si algo falla, devuelve /tmp para
     * que la API igual pueda arrancar (en Render free ese es el camino normal).
     */
    private Path resolverRutaEscribible(Path archivo) throws IOException {
        Path carpeta = archivo.getParent();
        if (carpeta != null && !Files.isDirectory(archivo)) {
            try {
                Files.createDirectories(carpeta);
                boolean carpetaOk = Files.isWritable(carpeta);
                boolean archivoOk = !Files.exists(archivo) || Files.isWritable(archivo);
                if (carpetaOk && archivoOk) {
                    return archivo;
                }
            } catch (IOException error) {
                log.warn("No se pudo preparar la carpeta {}: {}", carpeta, error.getMessage());
            }
        }

        Path alternativo = Path.of("/tmp/smartvolt.db").toAbsolutePath();
        Path carpetaAlternativa = alternativo.getParent();
        if (carpetaAlternativa != null) {
            Files.createDirectories(carpetaAlternativa);
        }
        log.warn("La ruta {} no es escribible. Se usa {}", archivo, alternativo);
        return alternativo;
    }
}
