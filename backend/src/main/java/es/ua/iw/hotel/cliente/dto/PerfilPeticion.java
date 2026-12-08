package es.ua.iw.hotel.cliente.dto;

import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = """
        Cambios del perfil: solo se modifican los campos que se envían. Para borrar un dato opcional, se envía \
        vacío (""). El correo no se cambia aquí.""")
public record PerfilPeticion(
        @Size(max = 80) @Pattern(regexp = NO_VACIO, message = "no puede estar vacío") String nombre,
        @Size(max = 120) @Pattern(regexp = NO_VACIO, message = "no puede estar vacío") String apellidos,
        @Schema(example = "+34 612 345 678") @Size(max = 25)
        @Pattern(regexp = "^$|^\\+?[0-9 ()-]{6,25}$", message = "no es un teléfono válido") String telefono,
        @Past LocalDate fechaNacimiento,
        @Size(max = 60) String nacionalidad,
        @Size(max = 60) String paisResidencia,
        @Size(max = 12) String codigoPostal,
        @Size(max = 80) String ciudad,
        @Schema(description = "Activar o desactivar las ofertas y novedades (RF-32)") Boolean aceptaBoletin) {

    static final String NO_VACIO = "(?s).*\\S.*";
}
