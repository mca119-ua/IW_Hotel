package es.ua.iw.hotel.usuarios.dto;

import java.time.LocalDate;

import es.ua.iw.hotel.modelo.Rol;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = """
        Datos para crear o modificar un usuario. Al modificar, los datos opcionales que se omiten no cambian y \
        un texto vacío ("") los borra. La contraseña la elige cada persona con el enlace del correo (RF-06).""")
public record UsuarioPeticion(
        @Schema(example = "Nuria") @NotBlank @Size(max = 80) String nombre,
        @Schema(example = "Campos Vera") @NotBlank @Size(max = 120) String apellidos,
        @Schema(example = "nuria.campos@hotelimperial.example") @NotBlank @Email @Size(max = 160) String email,
        @Schema(example = "RECEPCION") @NotNull Rol rol,
        @Schema(example = "+34 612 345 678") @Size(max = 25)
        @Pattern(regexp = "^$|^\\+?[0-9 ()-]{6,25}$", message = "no es un teléfono válido") String telefono,
        @Schema(example = "1991-09-08") @Past LocalDate fechaNacimiento,
        @Schema(example = "Española") @Size(max = 60) String nacionalidad,
        @Schema(example = "España") @Size(max = 60) String paisResidencia,
        @Schema(example = "03600") @Size(max = 12) String codigoPostal,
        @Schema(example = "Elda") @Size(max = 80) String ciudad) {
}
