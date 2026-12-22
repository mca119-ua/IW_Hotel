package es.ua.iw.hotel.recepcion.dto;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;

@Schema(description = "Registro de un cobro en el hotel (CU-22, RF-37). Si no se indica «importe», se cobra el total pendiente.")
public record CobroPeticion(
        @Schema(description = "Importe cobrado en euros (opcional; por defecto todo lo pendiente)", example = "480.00")
        @DecimalMin(value = "0.01", message = "debe ser mayor que 0")
        @Digits(integer = 8, fraction = 2) BigDecimal importe) {
}
