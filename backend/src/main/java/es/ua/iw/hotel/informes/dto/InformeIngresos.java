package es.ua.iw.hotel.informes.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import es.ua.iw.hotel.modelo.MetodoPago;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Ingresos por mes y por método de pago, comparados con el año anterior (CU-14).")
public record InformeIngresos(
        LocalDate desde,
        LocalDate hasta,
        @Schema(description = "Qué se cuenta y cómo") String explicacion,
        @Schema(example = "49000.00") BigDecimal cobrado,
        @Schema(example = "750.00") BigDecimal devuelto,
        @Schema(description = "Cobrado menos devuelto", example = "48250.00") BigDecimal neto,
        @Schema(description = "Neto en las mismas fechas del año anterior", example = "44250.00")
        BigDecimal netoAnioAnterior,
        @Schema(description = "Variación del neto respecto al año anterior, en %; null si aquel no fue positivo",
                example = "9.0") BigDecimal variacion,
        @Schema(description = "Un elemento por cada mes del rango, aunque no tenga ingresos") List<IngresosMes> porMes,
        List<IngresosMetodo> porMetodo) {

    public record IngresosMes(
            @Schema(example = "2026-11") String mes,
            @Schema(example = "49000.00") BigDecimal cobrado,
            @Schema(example = "750.00") BigDecimal devuelto,
            @Schema(example = "48250.00") BigDecimal neto,
            @Schema(description = "Parte del neto pagada en el hotel", example = "12250.00") BigDecimal netoEnHotel,
            @Schema(description = "Parte del neto pagada con tarjeta", example = "36000.00") BigDecimal netoTarjeta,
            @Schema(description = "Neto del mismo mes del año anterior", example = "44250.00")
            BigDecimal netoAnioAnterior) {
    }

    public record IngresosMetodo(
            MetodoPago metodo,
            @Schema(example = "36750.00") BigDecimal cobrado,
            @Schema(example = "750.00") BigDecimal devuelto,
            @Schema(example = "36000.00") BigDecimal neto) {
    }
}
