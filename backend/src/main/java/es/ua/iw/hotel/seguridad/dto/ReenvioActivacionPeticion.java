package es.ua.iw.hotel.seguridad.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Correo al que reenviar el enlace de activación de la cuenta.")
public record ReenvioActivacionPeticion(
        @Schema(example = "carlos.navarro@example.com") @NotBlank @Email @Size(max = 160) String email) {
}
