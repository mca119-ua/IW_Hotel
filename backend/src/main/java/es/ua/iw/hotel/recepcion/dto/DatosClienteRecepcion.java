package es.ua.iw.hotel.recepcion.dto;

import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Datos del cliente para una reserva en recepcion (CU-06, CU-07, RF-05, RF-21).
 * En las altas de recepcion bastan los datos imprescindibles (nombre, apellidos y correo).
 */
@Schema(description = "Datos del cliente. Si el correo o el teléfono ya pertenecen a una cuenta existente, se reutiliza "
        + "sin duplicarla; si no existe, se crea en PENDIENTE_ACTIVACION y se envía el enlace de activación.")
public record DatosClienteRecepcion(
        @Schema(example = "Ana") @NotBlank @Size(max = 80) String nombre,
        @Schema(example = "Pérez Ruiz") @NotBlank @Size(max = 120) String apellidos,
        @Schema(example = "ana.perez@example.com") @NotBlank @Email @Size(max = 160) String email,
        @Schema(example = "+34 611 222 333") @Size(max = 25)
        @Pattern(regexp = "^$|^\\+?[0-9 ()-]{6,25}$", message = "no es un teléfono válido") String telefono,
        @Past LocalDate fechaNacimiento,
        @Size(max = 60) String nacionalidad,
        @Size(max = 60) String paisResidencia,
        @Size(max = 12) String codigoPostal,
        @Size(max = 80) String ciudad) {
}
