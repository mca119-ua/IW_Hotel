package es.ua.iw.hotel.informes.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Ocupación de las habitaciones por noches, sin contar las bloqueadas (CU-13, RF-38).")
public record InformeOcupacion(
        LocalDate desde,
        LocalDate hasta,
        @Schema(description = "Qué se cuenta y cómo se descuentan las habitaciones bloqueadas") String explicacion,
        LineaOcupacion total,
        @Schema(description = "Noche con más ocupación del rango; null si no hubo ninguna habitación ocupada")
        LineaOcupacion diaMaximo,
        List<LineaOcupacion> porPeriodo,
        List<LineaOcupacion> porTipo,
        List<LineaOcupacion> porPlanta) {

    @Schema(description = "Ocupación de un día, un mes, un tipo de habitación, una planta o el total")
    public record LineaOcupacion(
            @Schema(example = "2026-11-14") String nombre,
            @Schema(description = "Habitaciones × noches", example = "40") long nochesTotales,
            @Schema(example = "2") long nochesBloqueadas,
            @Schema(description = "Totales menos bloqueadas", example = "38") long nochesDisponibles,
            @Schema(example = "29") long nochesOcupadas,
            @Schema(description = "Ocupadas / disponibles, en %", example = "76.3") BigDecimal ocupacion) {
    }
}
