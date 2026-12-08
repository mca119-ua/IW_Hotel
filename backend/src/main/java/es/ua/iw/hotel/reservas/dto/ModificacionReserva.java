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
        @Schema(description = "Total nuevo menos el anterior: positivo, a pagar de más; negativo, a devolver",
                example = "25.00") BigDecimal diferencia,
        OffsetDateTime inicio,
        OffsetDateTime fin,
        @Schema(description = "Espacio con las fechas nuevas (en una habitación puede cambiar)",
                example = "Habitación 102") String espacio) {
}
