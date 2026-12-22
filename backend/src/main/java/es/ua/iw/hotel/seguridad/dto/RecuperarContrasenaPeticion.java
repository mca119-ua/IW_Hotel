package es.ua.iw.hotel.seguridad.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Correo de la cuenta cuya contraseña se quiere recuperar.")
public record RecuperarContrasenaPeticion(
        @Schema(example = "lucia.martinez@example.com") @NotBlank @Email @Size(max = 160) String email) {
}
