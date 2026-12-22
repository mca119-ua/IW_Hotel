package es.ua.iw.hotel.recepcion.dto;

import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.Usuario;
import es.ua.iw.hotel.reservas.dto.ReservaDto;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resultado de crear una reserva desde recepción, con el cliente y quién la creó (RF-05, RF-26).")
public record ReservaRecepcionDto(
        ReservaDto reserva,
        ResumenUsuario cliente,
        ResumenUsuario creadaPor,
        @Schema(description = "true si se creó una cuenta nueva de cliente (y se envió enlace de activación)")
        boolean clienteNuevo) {

    public record ResumenUsuario(Long id, String nombre, String apellidos, String email, String telefono,
            EstadoUsuario estado) {

        public static ResumenUsuario de(Usuario u) {
            return new ResumenUsuario(u.getId(), u.getNombre(), u.getApellidos(), u.getEmail(), u.getTelefono(),
                    u.getEstado());
        }
    }
}
