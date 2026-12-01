package es.ua.iw.hotel.catalogo.dto;

import java.time.LocalDate;

import es.ua.iw.hotel.modelo.NivelTemporada;
import es.ua.iw.hotel.modelo.Temporada;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Periodo con un nivel de temporada; ambas fechas incluidas.")
public record TemporadaDto(
        @Schema(example = "9") Long id,
        NivelTemporada nivel,
        @Schema(example = "2027-07-01") LocalDate fechaInicio,
        @Schema(example = "2027-08-31") LocalDate fechaFin) {

    public static TemporadaDto de(Temporada t) {
        return new TemporadaDto(t.getId(), t.getNivel(), t.getFechaInicio(), t.getFechaFin());
    }
}
