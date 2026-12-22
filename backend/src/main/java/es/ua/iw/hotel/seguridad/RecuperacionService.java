package es.ua.iw.hotel.seguridad;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.ua.iw.hotel.correo.ServicioCorreo;
import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.TipoToken;
import es.ua.iw.hotel.modelo.Usuario;
import es.ua.iw.hotel.repositorio.UsuarioRepository;

/**
 * Recuperacion de contrasena olvidada mediante enlace de un solo uso con caducidad de 15 min
 * (CU-17, RF-06, RNF-07).
 *
 * <p>Nunca revela si un correo tiene cuenta: solo envia el correo si existe una cuenta activa,
 * invalidando los enlaces de recuperacion anteriores.</p>
 */
@Service
@Transactional
public class RecuperacionService {

    private final UsuarioRepository usuarios;
    private final EnlacesAcceso enlaces;
    private final ServicioCorreo correo;

    public RecuperacionService(UsuarioRepository usuarios, EnlacesAcceso enlaces, ServicioCorreo correo) {
        this.usuarios = usuarios;
        this.enlaces = enlaces;
        this.correo = correo;
    }

    /**
     * Crea un enlace de recuperacion (15 min) y lo envia por correo solo si existe una cuenta
     * en {@link EstadoUsuario#ACTIVO}. Si no existe o no esta activa, no hace nada (RNF-07).
     */
    public void solicitar(String email) {
        usuarios.findByEmailIgnoreCase(email.strip())
                .filter(u -> u.getEstado() == EstadoUsuario.ACTIVO)
                .ifPresent(this::enviarEnlaceRecuperacion);
    }

    private void enviarEnlaceRecuperacion(Usuario u) {
        String token = enlaces.crear(u.getId(), TipoToken.RECUPERACION);
        correo.enviarRecuperacion(u.getEmail(), u.getNombre(), token);
    }
}
