package es.ua.iw.hotel.catalogo.dto;

import java.time.LocalDate;

import es.ua.iw.hotel.modelo.NivelTemporada;
import es.ua.iw.hotel.modelo.TemporadaPeriodo;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Periodo de fechas (ambas incluidas) de una temporada.")
public record PeriodoTemporadaDto(
        @Schema(example = "14") Long id,
        @Schema(description = "Temporada a la que pertenece.") NivelTemporada nivel,
        @Schema(example = "2027-07-01") LocalDate fechaInicio,
        @Schema(example = "2027-08-31") LocalDate fechaFin) {

    public static PeriodoTemporadaDto de(TemporadaPeriodo p) {
        return new PeriodoTemporadaDto(p.getId(), p.getNivel(), p.getFechaInicio(), p.getFechaFin());
    }
}
