package es.ua.iw.hotel.seguridad.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Si la cuenta de un registro ya se ha activado.")
public record EstadoActivacion(
        @Schema(description = "«true» cuando se ha elegido la contraseña desde el enlace del correo. Si el correo ya "
                + "tenía cuenta, es siempre «false» (RNF-07).") boolean activada) {
}
