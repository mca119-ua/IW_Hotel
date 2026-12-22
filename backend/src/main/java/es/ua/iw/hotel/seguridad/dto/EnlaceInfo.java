package es.ua.iw.hotel.seguridad.dto;

import java.time.Instant;

import es.ua.iw.hotel.modelo.TipoToken;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Enlace vigente: para qué es, de quién y hasta cuándo vale.")
public record EnlaceInfo(
        @Schema(description = "ACTIVACION (cuenta nueva) o RECUPERACION (cambio o recuperación)") TipoToken tipo,
        @Schema(example = "Lucía") String nombre,
        @Schema(example = "lucia.martinez@example.com") String email,
        Instant caducaEn) {
}
