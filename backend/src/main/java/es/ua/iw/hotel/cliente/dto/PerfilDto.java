package es.ua.iw.hotel.cliente.dto;

import java.time.Instant;
import java.time.LocalDate;

import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.modelo.Usuario;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Datos personales del usuario de la sesión (RF-31).")
public record PerfilDto(
        @Schema(example = "4") Long id,
        @Schema(example = "Lucía") String nombre,
        @Schema(example = "Martínez Soler") String apellidos,
        @Schema(description = "No se cambia desde el perfil", example = "lucia.martinez@example.com") String email,
        @Schema(example = "+34 612 345 678") String telefono,
        @Schema(example = "1991-09-08") LocalDate fechaNacimiento,
        @Schema(example = "Española") String nacionalidad,
        @Schema(example = "España") String paisResidencia,
        @Schema(example = "03600") String codigoPostal,
        @Schema(example = "Elda") String ciudad,
        @Schema(description = "Recibir ofertas y novedades (RF-32); desactivado por defecto") boolean aceptaBoletin,
        Rol rol,
        Instant creadoEn) {

    public static PerfilDto de(Usuario u) {
        return new PerfilDto(u.getId(), u.getNombre(), u.getApellidos(), u.getEmail(), u.getTelefono(),
                u.getFechaNacimiento(), u.getNacionalidad(), u.getPaisResidencia(), u.getCodigoPostal(), u.getCiudad(),
                u.isAceptaBoletin(), u.getRol(), u.getCreadoEn());
    }
}
