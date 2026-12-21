package es.ua.iw.hotel.informes.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Reservas hechas en el rango, agregadas (CU-12). Sin datos personales.")
public record InformeReservas(
        LocalDate desde,
        LocalDate hasta,
        @Schema(description = "Qué se cuenta y cómo") String explicacion,
        @Schema(description = "Reservas hechas, incluidas las canceladas", example = "312") long total,
        List<DesgloseReservas> porEstado,
        List<DesgloseReservas> porOrigen,
        List<DesgloseReservas> porTipoEspacio,
        @Schema(description = "Un elemento por cada día o mes del rango, aunque no tenga reservas")
        List<ReservasPeriodo> porPeriodo) {

    public record DesgloseReservas(
            @Schema(description = "Estado, origen o tipo de espacio", example = "WEB") String nombre,
            @Schema(example = "218") long total,
            @Schema(description = "Sobre el total de reservas, en %", example = "69.9") BigDecimal porcentaje) {
    }

    public record ReservasPeriodo(
            @Schema(description = "Día (AAAA-MM-DD) o mes (AAAA-MM)", example = "2026-11-14") String periodo,
            @Schema(example = "12") long total,
            @Schema(example = "8") long web,
            @Schema(example = "4") long recepcion,
            @Schema(example = "11") long habitaciones,
            @Schema(example = "1") long salas,
            @Schema(example = "1") long canceladas) {
    }
}
