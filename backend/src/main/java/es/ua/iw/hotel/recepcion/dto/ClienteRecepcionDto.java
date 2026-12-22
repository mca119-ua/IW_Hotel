package es.ua.iw.hotel.recepcion.dto;

import java.math.BigDecimal;

import es.ua.iw.hotel.modelo.EstadoUsuario;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Ficha de cliente en el directorio de recepción.")
public record ClienteRecepcionDto(
        Long id,
        String nombre,
        String apellidos,
        String email,
        String telefono,
        String nacionalidad,
        String ciudad,
        String paisResidencia,
        EstadoUsuario estado,
        boolean emailConfirmado,
        int totalReservas,
        BigDecimal importePendiente) {
}
