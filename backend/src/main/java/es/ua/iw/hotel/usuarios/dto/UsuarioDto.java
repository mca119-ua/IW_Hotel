package es.ua.iw.hotel.usuarios.dto;

import java.time.Instant;
import java.time.LocalDate;

import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.modelo.Usuario;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Cuenta de usuario para su mantenimiento. No incluye la contraseña, su hash ni los enlaces.")
public record UsuarioDto(
        @Schema(example = "12") Long id,
        @Schema(example = "Nuria") String nombre,
        @Schema(example = "Campos Vera") String apellidos,
        @Schema(example = "nuria.campos@hotelimperial.example") String email,
        @Schema(example = "+34 612 345 678") String telefono,
        @Schema(example = "1991-09-08") LocalDate fechaNacimiento,
        @Schema(example = "Española") String nacionalidad,
        @Schema(example = "España") String paisResidencia,
        @Schema(example = "03600") String codigoPostal,
        @Schema(example = "Elda") String ciudad,
        Rol rol,
        EstadoUsuario estado,
        @Schema(description = "Si ha usado un enlace enviado a ese correo") boolean emailConfirmado,
        @Schema(description = "Su titular eliminó la cuenta (RF-34): no quedan datos personales y no se puede "
                + "modificar ni activar") boolean eliminado,
        Instant creadoEn) {

    public static UsuarioDto de(Usuario u) {
        return new UsuarioDto(u.getId(), u.getNombre(), u.getApellidos(), u.getEmail(), u.getTelefono(),
                u.getFechaNacimiento(), u.getNacionalidad(), u.getPaisResidencia(), u.getCodigoPostal(), u.getCiudad(),
                u.getRol(), u.getEstado(), u.isEmailConfirmado(), u.isEliminado(), u.getCreadoEn());
    }
}
