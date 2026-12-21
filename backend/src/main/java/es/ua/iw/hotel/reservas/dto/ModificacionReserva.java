package es.ua.iw.hotel.reservas.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resultado de cambiar las fechas: la diferencia de precio y, si se ha aplicado, la reserva nueva.")
public record ModificacionReserva(
        @Schema(description = "La reserva ya modificada; nula si solo se ha simulado") ReservaDto reserva,
        @Schema(description = "Si el cambio se ha guardado (false con simular=true)") boolean aplicada,
        @Schema(example = "387.00") BigDecimal totalAnterior,
        @Schema(example = "412.00") BigDecimal totalNuevo,
        @Schema(description = "Total nuevo menos el anterior: positivo si sube el precio y negativo si baja",
                example = "25.00") BigDecimal diferencia,
        @Schema(description = "Lo cobrado que supera el total nuevo y se devuelve por el mismo método de pago; 0 si no "
                + "se había pagado", example = "0.00") BigDecimal aDevolver,
        @Schema(description = "Lo que queda por pagar con las fechas nuevas", example = "25.00")
        BigDecimal pendiente,
        OffsetDateTime inicio,
        OffsetDateTime fin,
        @Schema(description = "Espacio con las fechas nuevas (en una habitación puede cambiar)",
                example = "Habitación 102") String espacio) {
}
