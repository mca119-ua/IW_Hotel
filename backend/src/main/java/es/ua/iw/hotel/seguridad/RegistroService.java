package es.ua.iw.hotel.seguridad;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.ua.iw.hotel.correo.ServicioCorreo;
import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.TipoToken;
import es.ua.iw.hotel.modelo.Usuario;
import es.ua.iw.hotel.repositorio.UsuarioRepository;
import es.ua.iw.hotel.seguridad.dto.RegistroPeticion;

/**
 * Registro de clientes nuevos y envio del enlace de activacion (CU-02, RF-06, RF-21, RNF-07).
 *
 * <p>Nunca revela si un correo ya tiene cuenta: si el correo existe y la cuenta esta activa o
 * desactivada no se crea nada ni se lanza error; si sigue pendiente de activar se le envia un
 * enlace nuevo invalidando el anterior.</p>
 */
@Service
@Transactional
public class RegistroService {

    private final UsuarioRepository usuarios;
    private final EnlacesAcceso enlaces;
    private final ServicioCorreo correo;
    private final EsperaActivacionService esperas;

    public RegistroService(UsuarioRepository usuarios, EnlacesAcceso enlaces, ServicioCorreo correo,
            EsperaActivacionService esperas) {
        this.usuarios = usuarios;
        this.enlaces = enlaces;
        this.correo = correo;
        this.esperas = esperas;
    }

    /**
     * Registra un cliente en {@link EstadoUsuario#PENDIENTE_ACTIVACION} y envia el enlace de activacion.
     * Si el correo ya existe y la cuenta esta activa o desactivada, no hace nada (RNF-07).
     *
     * @return identificador con el que la web espera la activacion (RF-42); se devuelve siempre (RNF-07)
     */
    public String registrar(RegistroPeticion p) {
        Optional<Usuario> existente = usuarios.findByEmailIgnoreCase(p.email().strip());
        if (existente.isPresent()) {
            Usuario u = existente.get();
            if (u.getEstado() != EstadoUsuario.PENDIENTE_ACTIVACION) {
                return esperas.crear(null);
            }
            enviarEnlaceActivacion(u);
            return esperas.crear(u.getId());
        }
        Usuario nuevo = usuarios.save(Usuario.nuevoCliente(p.nombre(), p.apellidos(), p.email(), p.telefono(),
                p.fechaNacimiento(), p.nacionalidad(), p.paisResidencia(), p.codigoPostal(), p.ciudad(),
                p.quiereBoletin()));
        enviarEnlaceActivacion(nuevo);
        return esperas.crear(nuevo.getId());
    }

    /**
     * Reenvia un enlace nuevo de activacion (invalidando el anterior) solo si el correo pertenece a una
     * cuenta en {@link EstadoUsuario#PENDIENTE_ACTIVACION}. Si no, no hace nada (RNF-07).
     */
    public void reenviarActivacion(String email) {
        usuarios.findByEmailIgnoreCase(email.strip())
                .filter(u -> u.getEstado() == EstadoUsuario.PENDIENTE_ACTIVACION)
                .ifPresent(this::enviarEnlaceActivacion);
    }

    private void enviarEnlaceActivacion(Usuario u) {
        String token = enlaces.crear(u.getId(), TipoToken.ACTIVACION);
        correo.enviarActivacion(u.getEmail(), u.getNombre(), token);
    }
}
