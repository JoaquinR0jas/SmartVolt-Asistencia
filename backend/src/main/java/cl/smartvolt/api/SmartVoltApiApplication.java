package cl.smartvolt.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Punto de entrada del microservicio SmartVolt.
 */
@SpringBootApplication
public class SmartVoltApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(SmartVoltApiApplication.class, args);
    }
}
