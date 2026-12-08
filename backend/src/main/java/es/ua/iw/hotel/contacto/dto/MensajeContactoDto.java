package es.ua.iw.hotel.contacto.dto;

import java.time.Instant;

import es.ua.iw.hotel.modelo.MensajeContacto;
import io.swagger.v3.oas.annotations.media.Schema;

/** Mensaje de contacto tal como se guarda y se devuelve. */
public record MensajeContactoDto(
        @Schema(example = "5") Long id,
        @Schema(example = "Ana Ruiz") String nombre,
        @Schema(example = "ana.ruiz@example.com") String email,
        @Schema(example = "¿El aparcamiento se puede reservar junto con la habitación?") String mensaje,
        @Schema(example = "2026-12-08T10:00:00Z") Instant enviadoEn) {

    public static MensajeContactoDto de(MensajeContacto mensaje) {
        return new MensajeContactoDto(mensaje.getId(), mensaje.getNombre(), mensaje.getEmail(), mensaje.getMensaje(),
                mensaje.getEnviadoEn());
    }
}
