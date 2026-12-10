package es.ua.iw.hotel.seguridad.dto;

import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Datos del formulario de registro de clientes (CU-02, RF-21, RNF-08). */
@Schema(description = "Datos para registrar una cuenta nueva de cliente. La contraseña se elige después desde el "
        + "enlace de activación enviado por correo (RF-06).")
public record RegistroPeticion(
        @Schema(example = "Carlos") @NotBlank @Size(max = 80) String nombre,
        @Schema(example = "Navarro Gómez") @NotBlank @Size(max = 120) String apellidos,
        @Schema(example = "1995-04-12") @NotNull @Past LocalDate fechaNacimiento,
        @Schema(example = "Española") @NotBlank @Size(max = 60) String nacionalidad,
        @Schema(example = "carlos.navarro@example.com") @NotBlank @Email @Size(max = 160) String email,
        @Schema(example = "+34 612 345 678") @NotBlank @Size(max = 25)
        @Pattern(regexp = "^\\+?[0-9 ()-]{6,25}$", message = "no es un teléfono válido") String telefono,
        @Schema(example = "España") @NotBlank @Size(max = 60) String paisResidencia,
        @Schema(example = "03001") @NotBlank @Size(max = 12) String codigoPostal,
        @Schema(example = "Alicante") @NotBlank @Size(max = 80) String ciudad,
        @Schema(description = "Aceptación de la política de privacidad (RNF-08).", example = "true")
        @AssertTrue(message = "Debes aceptar la política de privacidad.") boolean privacidad,
        @Schema(description = "Opcional: recibir ofertas y novedades (RF-32). Desactivado por defecto.", example = "false")
        Boolean aceptaBoletin) {

    public boolean quiereBoletin() {
        return Boolean.TRUE.equals(aceptaBoletin);
    }
}
