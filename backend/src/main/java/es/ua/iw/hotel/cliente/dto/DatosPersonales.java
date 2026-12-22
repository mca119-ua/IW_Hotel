package es.ua.iw.hotel.cliente.dto;

import java.time.Instant;
import java.util.List;

import es.ua.iw.hotel.reservas.dto.ReservaDto;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Copia de los datos personales y las reservas del usuario (RF-33).")
public record DatosPersonales(Instant exportadoEn, PerfilDto perfil, List<ReservaDto> reservas) {
}
