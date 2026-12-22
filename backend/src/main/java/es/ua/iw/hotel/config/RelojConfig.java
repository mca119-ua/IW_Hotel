package es.ua.iw.hotel.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import es.ua.iw.hotel.disponibilidad.DisponibilidadService;

/** Reloj del sistema en la zona del hotel. Se inyecta para poder fijar la fecha en las pruebas. */
@Configuration
public class RelojConfig {

    @Bean
    Clock reloj() {
        return Clock.system(DisponibilidadService.ZONA_HOTEL);
    }
}
