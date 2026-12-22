package es.ua.iw.hotel.informes.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Uso de las salas de conferencias: horas, ocupación e ingresos (CU-14).")
public record InformeSalas(
        LocalDate desde,
        LocalDate hasta,
        @Schema(description = "Qué se cuenta y cómo") String explicacion,
        LineaSala total,
        List<LineaSala> porSala,
        List<LineaSala> porPeriodo) {

    @Schema(description = "Uso de una sala, o de todas en un día, un mes o el rango completo")
    public record LineaSala(
            @Schema(example = "Sala Poniente") String nombre,
            @Schema(example = "18") long reservas,
            @Schema(example = "96.0") BigDecimal horasReservadas,
            @Schema(description = "Jornada de 8 horas por sala y día, menos las horas bloqueadas", example = "240.0")
            BigDecimal horasDisponibles,
            @Schema(description = "Uso de la jornada disponible, en %", example = "40.0") BigDecimal ocupacion,
            @Schema(description = "Lo ya pagado de esas reservas", example = "5760.00") BigDecimal ingresos) {
    }
}
