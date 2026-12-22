package es.ua.iw.hotel.catalogo.dto;

import java.time.LocalDate;

import es.ua.iw.hotel.modelo.NivelTemporada;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Periodo de fechas (ambas incluidas) de una temporada. No puede solaparse con otro periodo.")
public record PeriodoTemporadaPeticion(
        @Schema(description = "Temporada a la que pertenece.") @NotNull NivelTemporada nivel,
        @Schema(example = "2029-07-01") @NotNull LocalDate fechaInicio,
        @Schema(example = "2029-08-31") @NotNull LocalDate fechaFin) {
}
