package es.ua.iw.hotel.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Activa las tareas programadas (p. ej. cancelar los pagos caducados). Se desactivan con hotel.tareas.activas=false. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "hotel.tareas.activas", havingValue = "true", matchIfMissing = true)
public class TareasConfig {
}
