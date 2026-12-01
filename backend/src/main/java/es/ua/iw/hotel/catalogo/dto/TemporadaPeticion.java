package es.ua.iw.hotel.catalogo.dto;

import java.time.LocalDate;

import es.ua.iw.hotel.modelo.NivelTemporada;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record TemporadaPeticion(
        @NotNull NivelTemporada nivel,
        @Schema(example = "2029-07-01") @NotNull LocalDate fechaInicio,
        @Schema(example = "2029-08-31") @NotNull LocalDate fechaFin) {
}
