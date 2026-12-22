package es.ua.iw.hotel.seguridad.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Respuesta neutra que no revela si un correo tiene cuenta (RNF-07).")
public record MensajeRespuesta(String mensaje) {
}
