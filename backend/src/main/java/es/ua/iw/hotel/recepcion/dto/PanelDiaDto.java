package es.ua.iw.hotel.recepcion.dto;

import java.time.LocalDate;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Panel operativo del día en recepción: llegadas, salidas, ocupación y bloqueos (CU-21, RF-13).")
public record PanelDiaDto(
        LocalDate fecha,
        List<ReservaRecepcionDetalleDto> llegadas,
        List<ReservaRecepcionDetalleDto> salidas,
        OcupacionDia ocupacion,
        List<BloqueoDto> bloqueos) {

    public record OcupacionDia(
            int habitacionesTotales,
            int habitacionesOcupadas,
            int habitacionesBloqueadas,
            int salasTotales,
            int salasOcupadas,
            int salasBloqueadas) {
    }
}
