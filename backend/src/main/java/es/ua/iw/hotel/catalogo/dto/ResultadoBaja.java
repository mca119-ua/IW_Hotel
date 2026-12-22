package es.ua.iw.hotel.catalogo.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resultado de dar de baja un espacio que tiene reservas o bloqueos: se desactiva en "
        + "lugar de borrarse (RF-28).")
public record ResultadoBaja(
        @Schema(example = "DESACTIVADA") String resultado,
        @Schema(example = "La habitación tiene reservas o bloqueos: se ha desactivado en lugar de eliminarse.")
        String mensaje) {
}
