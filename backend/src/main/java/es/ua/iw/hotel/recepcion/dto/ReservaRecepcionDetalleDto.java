package es.ua.iw.hotel.recepcion.dto;

import java.math.BigDecimal;

import es.ua.iw.hotel.recepcion.dto.ReservaRecepcionDto.ResumenUsuario;
import es.ua.iw.hotel.reservas.dto.ReservaDto;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Vista de recepción de una reserva: incluye cliente, quién la creó y estado de cobro (RF-26, RF-36).")
public record ReservaRecepcionDetalleDto(
        ReservaDto reserva,
        ResumenUsuario cliente,
        ResumenUsuario creadaPor,
        @Schema(description = "Importe ya cobrado, sin lo devuelto", example = "0.00") BigDecimal importePagado,
        @Schema(description = "Importe pendiente de cobro", example = "480.00") BigDecimal importePendiente) {
}
