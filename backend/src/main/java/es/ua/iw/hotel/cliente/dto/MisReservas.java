package es.ua.iw.hotel.cliente.dto;

import java.util.List;

import es.ua.iw.hotel.reservas.dto.ReservaDto;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Reservas del cliente separadas por estado (CU-16).")
public record MisReservas(
        @Schema(description = "No canceladas que aún no han terminado (también la estancia en curso), de la más "
                + "próxima a la más lejana") List<ReservaDto> futuras,
        @Schema(description = "Ya terminadas, de la más reciente a la más antigua") List<ReservaDto> pasadas,
        @Schema(description = "Canceladas, de la entrada más reciente a la más antigua") List<ReservaDto> canceladas) {
}
