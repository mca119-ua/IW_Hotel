package es.ua.iw.hotel.hola;

import java.time.OffsetDateTime;
import java.util.Map;

import org.springframework.boot.SpringBootVersion;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint de prueba del entorno: comprueba que el backend responde
 * y que tiene conexion con PostgreSQL.
 */
@RestController
@RequestMapping("/api")
public class HolaController {

    private final JdbcTemplate jdbc;

    public HolaController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/hola")
    public Map<String, Object> hola() {
        String baseDatos = jdbc.queryForObject("SELECT version()", String.class);
        return Map.of(
                "mensaje", "Hola mundo desde el backend del Hotel Imperial",
                "springBoot", SpringBootVersion.getVersion(),
                "java", System.getProperty("java.version"),
                "baseDatos", baseDatos,
                "fecha", OffsetDateTime.now().toString());
    }
}
