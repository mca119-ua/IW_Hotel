package es.ua.iw.hotel.seguridad.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Respuesta del registro. Es igual tanto si el correo ya tenía cuenta como si no (RNF-07).")
public record RegistroRespuesta(
        String mensaje,
        @Schema(description = "Identificador aleatorio, de un solo uso y válido 24 horas, para saber si la cuenta se "
                + "ha activado y canjearlo por la sesión (RF-39, RF-42). No debe guardarse fuera del navegador "
                + "del cliente.") String identificador) {
}
