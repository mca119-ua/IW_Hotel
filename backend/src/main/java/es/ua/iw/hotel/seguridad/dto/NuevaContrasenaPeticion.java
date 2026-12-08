package es.ua.iw.hotel.seguridad.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

@Schema(description = "Contraseña elegida desde un enlace de un solo uso.")
public record NuevaContrasenaPeticion(
        @NotBlank String token,
        @Schema(description = "Entre 8 y 72 caracteres, con al menos una letra y un número", example = "Imperial2027!")
        @NotBlank @Pattern(regexp = NuevaContrasenaPeticion.REGLA, message = "debe tener entre 8 y 72 caracteres, con al menos una letra y un número")
        String password) {

    public static final String REGLA = "^(?=.*\\p{L})(?=.*\\d).{8,72}$";
}
