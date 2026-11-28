package cl.smartvolt.api.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteDataSource;

/**
 * Configura la base SQLite sin JPA.
 * JdbcTemplate obtiene las conexiones de este DataSource.
 */
@Configuration
public class ConfiguracionBaseDatos {

    @Bean
    public DataSource dataSource(@Value("${smartvolt.db-path}") String rutaBase) throws IOException {
        Path archivo = Path.of(rutaBase).toAbsolutePath();
        if (archivo.getParent() != null) {
            Files.createDirectories(archivo.getParent());
        }

        SQLiteConfig configuracion = new SQLiteConfig();
        configuracion.setBusyTimeout(5000);
        configuracion.enforceForeignKeys(true);
        configuracion.setSynchronous(SQLiteConfig.SynchronousMode.NORMAL);

        SQLiteDataSource dataSource = new SQLiteDataSource(configuracion);
        dataSource.setUrl("jdbc:sqlite:" + archivo);
        return dataSource;
    }
}
