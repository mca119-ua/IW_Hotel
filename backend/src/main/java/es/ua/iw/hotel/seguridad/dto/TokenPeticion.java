package es.ua.iw.hotel.seguridad.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Credenciales de un usuario con la cuenta activada.")
public record TokenPeticion(
        @Schema(example = "elena.ortiz@hotelimperial.example") @NotBlank @Email String email,
        @Schema(example = "Imperial2026!") @NotBlank String password,
        @Schema(description = "«Recordarme 30 días»: la sesión dura 30 días y no se cierra por inactividad. "
                + "Por defecto, false.") Boolean recordar) {

    public boolean recordarSesion() {
        return Boolean.TRUE.equals(recordar);
    }
}
