package es.ua.iw.hotel.recepcion.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

import es.ua.iw.hotel.modelo.EstadoPago;
import es.ua.iw.hotel.modelo.MetodoPago;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resultado de registrar un cobro en el hotel (CU-22, RF-37).")
public record CobroDto(
        Long pagoId,
        String localizador,
        MetodoPago metodo,
        EstadoPago estado,
        BigDecimal importe,
        OffsetDateTime fecha,
        BigDecimal totalReserva,
        BigDecimal totalPagado,
        BigDecimal importePendiente) {
}
