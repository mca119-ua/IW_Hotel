package es.ua.iw.hotel.disponibilidad.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import es.ua.iw.hotel.modelo.NivelTemporada;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Precio de una noche de la estancia, según la temporada de esa fecha (RF-16).")
public record PrecioDia(
        @Schema(example = "2027-06-30") LocalDate fecha,
        NivelTemporada temporada,
        @Schema(example = "120.00") BigDecimal precio) {
}
