package es.ua.iw.hotel.contacto.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Datos del formulario de contacto (RF-30, RNF-08). */
public record MensajeContactoPeticion(
        @Schema(example = "Ana Ruiz") @NotBlank @Size(max = 100) String nombre,
        @Schema(example = "ana.ruiz@example.com") @NotBlank @Email @Size(max = 160) String email,
        @Schema(example = "¿El aparcamiento se puede reservar junto con la habitación?")
        @NotBlank @Size(max = 2000) String mensaje,
        @Schema(description = "Aceptación de la política de privacidad.", example = "true")
        @AssertTrue(message = "Debes aceptar la política de privacidad.") boolean privacidad) {
}
