package es.ua.iw.hotel.seguridad.dto;

import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Sesión abierta del usuario, para verlas y cerrarlas desde el perfil (RF-31).")
public record SesionDto(
        @Schema(example = "12") Long id,
        @Schema(description = "Navegador y sistema", example = "Chrome · Windows") String dispositivo,
        @Schema(description = "Si se marcó «Recordarme 30 días»") boolean recordar,
        Instant creadaEn,
        Instant ultimaActividad,
        Instant caducaEn,
        @Schema(description = "Si es la sesión desde la que se hace la petición") boolean actual) {
}
