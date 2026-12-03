package es.ua.iw.hotel.catalogo.dto;

import java.util.List;

import es.ua.iw.hotel.modelo.NivelTemporada;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Temporada (baja, media o alta) con los periodos de fechas que abarca. El precio de cada noche u "
        + "hora es la tarifa de la temporada de su fecha (RF-16).")
public record TemporadaDto(
        @Schema(example = "3") Long id,
        NivelTemporada nivel,
        @Schema(example = "Temporada alta") String nombre,
        @Schema(description = "Periodos de fechas, ordenados.") List<PeriodoTemporadaDto> periodos) {
}
