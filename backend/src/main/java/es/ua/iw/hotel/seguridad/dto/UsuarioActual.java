package es.ua.iw.hotel.seguridad.dto;

import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.modelo.Usuario;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Datos básicos del usuario autenticado. El rol sirve para llevarlo a su panel.")
public record UsuarioActual(
        @Schema(example = "1") Long id,
        @Schema(example = "Elena") String nombre,
        @Schema(example = "Ortiz") String apellidos,
        @Schema(example = "elena.ortiz@hotelimperial.example") String email,
        Rol rol,
        @Schema(description = "Estado de la cuenta.") EstadoUsuario estado) {

    public static UsuarioActual de(Usuario u) {
        return new UsuarioActual(u.getId(), u.getNombre(), u.getApellidos(), u.getEmail(), u.getRol(), u.getEstado());
    }
}
