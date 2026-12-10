package es.ua.iw.hotel.recepcion.dto;

import java.math.BigDecimal;
import java.util.List;

import es.ua.iw.hotel.recepcion.dto.ReservaRecepcionDto.ResumenUsuario;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Cliente con estancia o reserva activa hoy y su importe pendiente de cobro (CU-22, RF-37).")
public record ClienteAlojadoDto(
        ResumenUsuario cliente,
        List<ReservaRecepcionDetalleDto> reservasActivas,
        @Schema(description = "Suma pendiente de cobro de sus reservas activas hoy", example = "480.00")
        BigDecimal importePendienteTotal) {
}
