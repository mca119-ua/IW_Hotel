package es.ua.iw.hotel.informes.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Indicadores del panel del webmaster (RF-13). Coinciden con los totales de los otros informes.")
public record InformeResumen(
        LocalDate desde,
        LocalDate hasta,
        @Schema(description = "Ingresos netos: cobrado menos devuelto", example = "48250.00") BigDecimal ingresos,
        @Schema(description = "Ocupación media de las habitaciones, en %", example = "74.0") BigDecimal ocupacion,
        @Schema(example = "888") long nochesOcupadas,
        @Schema(description = "Sin contar las bloqueadas", example = "1200") long nochesDisponibles,
        @Schema(description = "Reservas hechas en el rango, incluidas las canceladas", example = "312") long reservas,
        @Schema(example = "28") long reservasCanceladas,
        @Schema(description = "Uso de las salas, en %", example = "29.0") BigDecimal usoSalas,
        @Schema(description = "Horas de sala reservadas", example = "209.0") BigDecimal horasSalas) {
}
