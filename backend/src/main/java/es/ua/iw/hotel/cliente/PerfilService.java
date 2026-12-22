package es.ua.iw.hotel.cliente;

import java.time.Clock;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.ua.iw.hotel.cliente.dto.DatosPersonales;
import es.ua.iw.hotel.cliente.dto.PerfilDto;
import es.ua.iw.hotel.cliente.dto.PerfilPeticion;
import es.ua.iw.hotel.comun.ConflictoException;
import es.ua.iw.hotel.comun.RecursoNoEncontradoException;
import es.ua.iw.hotel.comun.ReglaNegocioException;
import es.ua.iw.hotel.correo.ServicioCorreo;
import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.modelo.TipoToken;
import es.ua.iw.hotel.modelo.Usuario;
import es.ua.iw.hotel.repositorio.ReservaRepository;
import es.ua.iw.hotel.repositorio.TokenAccesoRepository;
import es.ua.iw.hotel.repositorio.UsuarioRepository;
import es.ua.iw.hotel.reservas.ReservaService;
import es.ua.iw.hotel.seguridad.EnlacesAcceso;
import es.ua.iw.hotel.seguridad.SesionService;

/** Perfil y seguridad de la cuenta (CU-18) y descarga o eliminacion de los datos (CU-19). */
@Service
@Transactional
public class PerfilService {

    private final UsuarioRepository usuarios;
    private final ReservaRepository reservas;
    private final ReservaService reservaService;
    private final TokenAccesoRepository tokens;
    private final EnlacesAcceso enlaces;
    private final SesionService sesiones;
    private final ServicioCorreo correo;
    private final Clock reloj;

    public PerfilService(UsuarioRepository usuarios, ReservaRepository reservas, ReservaService reservaService,
            TokenAccesoRepository tokens, EnlacesAcceso enlaces, SesionService sesiones, ServicioCorreo correo,
            Clock reloj) {
        this.usuarios = usuarios;
        this.reservas = reservas;
        this.reservaService = reservaService;
        this.tokens = tokens;
        this.enlaces = enlaces;
        this.sesiones = sesiones;
        this.correo = correo;
        this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public PerfilDto perfil(Long usuarioId) {
        return PerfilDto.de(usuario(usuarioId));
    }

    /** Cambia solo los campos enviados; un campo opcional vacio se borra (RF-31, RF-32). */
    public PerfilDto actualizar(Long usuarioId, PerfilPeticion p) {
        Usuario u = usuario(usuarioId);
        if (p.nombre() != null) {
            u.setNombre(p.nombre().strip());
        }
        if (p.apellidos() != null) {
            u.setApellidos(p.apellidos().strip());
        }
        if (p.telefono() != null) {
            u.setTelefono(opcional(p.telefono()));
        }
        if (p.fechaNacimiento() != null) {
            u.setFechaNacimiento(p.fechaNacimiento());
        }
        if (p.nacionalidad() != null) {
            u.setNacionalidad(opcional(p.nacionalidad()));
        }
        if (p.paisResidencia() != null) {
            u.setPaisResidencia(opcional(p.paisResidencia()));
        }
        if (p.codigoPostal() != null) {
            u.setCodigoPostal(opcional(p.codigoPostal()));
        }
        if (p.ciudad() != null) {
            u.setCiudad(opcional(p.ciudad()));
        }
        if (p.aceptaBoletin() != null) {
            u.setAceptaBoletin(p.aceptaBoletin());
        }
        return PerfilDto.de(u);
    }

    /**
     * Envia al correo del usuario un enlace de un solo uso (15 min) para elegir una contrasena nueva (RF-31).
     * Al usarlo se cierran todas sus sesiones.
     */
    public void pedirCambioContrasena(Long usuarioId) {
        Usuario u = usuario(usuarioId);
        String token = enlaces.crear(u.getId(), TipoToken.RECUPERACION);
        correo.enviarRecuperacion(u.getEmail(), u.getNombre(), token);
    }

    /** Datos personales y reservas, para descargarlos (RF-33). */
    @Transactional(readOnly = true)
    public DatosPersonales exportar(Long usuarioId) {
        return new DatosPersonales(reloj.instant(), PerfilDto.de(usuario(usuarioId)), reservaService.deCliente(usuarioId));
    }

    /**
     * Elimina la cuenta de un cliente sin reservas pendientes (RF-34): borra sus datos personales, sus enlaces y
     * cierra sus sesiones. Las reservas pasadas se conservan sin nombre.
     */
    public void eliminar(Long usuarioId) {
        Usuario u = usuario(usuarioId);
        if (u.getRol() != Rol.CLIENTE) {
            throw new ReglaNegocioException("Las cuentas del personal del hotel no se eliminan desde el perfil: "
                    + "las gestiona el webmaster.");
        }
        List<String> pendientes = reservas.localizadoresPendientes(usuarioId, reloj.instant());
        if (!pendientes.isEmpty()) {
            throw new ConflictoException("Tienes reservas pendientes (" + String.join(", ", pendientes) + "). "
                    + "Cancélalas o espera a que terminen para eliminar la cuenta.");
        }
        u.anonimizar();
        tokens.borrarDeUsuario(usuarioId);
        sesiones.cerrarTodas(usuarioId);
    }

    private Usuario usuario(Long id) {
        return usuarios.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Usuario", id));
    }

    private static String opcional(String valor) {
        return valor.isBlank() ? null : valor.strip();
    }
}
