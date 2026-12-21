package es.ua.iw.hotel.usuarios;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.ua.iw.hotel.comun.ConflictoException;
import es.ua.iw.hotel.comun.RecursoNoEncontradoException;
import es.ua.iw.hotel.comun.ReglaNegocioException;
import es.ua.iw.hotel.correo.ServicioCorreo;
import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.modelo.TipoToken;
import es.ua.iw.hotel.modelo.Usuario;
import es.ua.iw.hotel.repositorio.BloqueoRepository;
import es.ua.iw.hotel.repositorio.EsperaActivacionRepository;
import es.ua.iw.hotel.repositorio.ReservaRepository;
import es.ua.iw.hotel.repositorio.TokenAccesoRepository;
import es.ua.iw.hotel.repositorio.UsuarioRepository;
import es.ua.iw.hotel.seguridad.EnlacesAcceso;
import es.ua.iw.hotel.seguridad.SesionService;
import es.ua.iw.hotel.usuarios.dto.UsuarioDto;
import es.ua.iw.hotel.usuarios.dto.UsuarioPeticion;

/**
 * Mantenimiento de usuarios por el webmaster (CU-11, RF-08, RF-28).
 *
 * <p>Nadie elige la contrasena de otra persona: se le envia un enlace de un solo uso (RF-06). Siempre queda al
 * menos un webmaster activo, y ninguno puede quitarse el acceso a si mismo.</p>
 */
@Service
@Transactional
public class UsuarioService {

    private static final Sort POR_APELLIDOS = Sort.by("apellidos", "nombre", "id");

    private final UsuarioRepository usuarios;
    private final ReservaRepository reservas;
    private final BloqueoRepository bloqueos;
    private final TokenAccesoRepository tokens;
    private final EsperaActivacionRepository esperas;
    private final EnlacesAcceso enlaces;
    private final SesionService sesiones;
    private final ServicioCorreo correo;

    public UsuarioService(UsuarioRepository usuarios, ReservaRepository reservas, BloqueoRepository bloqueos,
            TokenAccesoRepository tokens, EsperaActivacionRepository esperas, EnlacesAcceso enlaces,
            SesionService sesiones, ServicioCorreo correo) {
        this.usuarios = usuarios;
        this.reservas = reservas;
        this.bloqueos = bloqueos;
        this.tokens = tokens;
        this.esperas = esperas;
        this.enlaces = enlaces;
        this.sesiones = sesiones;
        this.correo = correo;
    }

    /** Filtros opcionales: los nulos no se aplican. Busca cada palabra en el nombre, los apellidos o el correo. */
    @Transactional(readOnly = true)
    public List<UsuarioDto> listar(Rol rol, EstadoUsuario estado, String buscar) {
        List<String> palabras = buscar == null ? List.of()
                : Stream.of(normalizar(buscar).split("\\s+")).filter(p -> !p.isEmpty()).toList();
        return usuarios.findAll(POR_APELLIDOS).stream()
                .filter(u -> rol == null || u.getRol() == rol)
                .filter(u -> estado == null || u.getEstado() == estado)
                .filter(u -> {
                    String texto = normalizar(u.getNombre() + " " + u.getApellidos() + " " + u.getEmail());
                    return palabras.stream().allMatch(texto::contains);
                })
                .map(UsuarioDto::de)
                .toList();
    }

    @Transactional(readOnly = true)
    public UsuarioDto obtener(Long id) {
        return UsuarioDto.de(usuario(id));
    }

    /** Crea la cuenta pendiente de activar y envia el enlace para elegir la contrasena. */
    public UsuarioDto crear(UsuarioPeticion p) {
        comprobarCorreoLibre(p.email(), null);
        Usuario u = Usuario.nuevoCliente(p.nombre(), p.apellidos(), p.email(), null, null, null, null, null, null,
                false);
        u.setRol(p.rol());
        copiarOpcionales(p, u);
        guardar(u);
        enviarEnlace(u);
        return UsuarioDto.de(u);
    }

    /**
     * Cambia los datos y el rol. Un cambio de rol cierra las sesiones, porque el rol va en el token; uno de
     * correo anula los enlaces que se enviaron al anterior.
     */
    public UsuarioDto actualizar(Long id, UsuarioPeticion p, Long autorId) {
        List<Usuario> webmasters = usuarios.findByRolOrderById(Rol.WEBMASTER);
        Usuario u = usuarioConDatos(id);
        comprobarCorreoLibre(p.email(), id);
        boolean cambiaRol = u.getRol() != p.rol();
        boolean cambiaCorreo = !u.getEmail().equalsIgnoreCase(p.email().strip());
        if (cambiaRol) {
            comprobarQuedaWebmaster(u, autorId, webmasters, "quitarte el rol de webmaster");
            u.setRol(p.rol());
        }
        u.setNombre(p.nombre().strip());
        u.setApellidos(p.apellidos().strip());
        copiarOpcionales(p, u);
        if (cambiaCorreo) {
            u.cambiarEmail(p.email());
        }
        guardar(u);
        if (cambiaRol) {
            sesiones.cerrarTodas(id);
        }
        if (cambiaCorreo) {
            anularEnlaces(id);
            if (u.getEstado() == EstadoUsuario.PENDIENTE_ACTIVACION) {
                enviarEnlace(u);
            }
        }
        return UsuarioDto.de(u);
    }

    /** Activa o desactiva la cuenta. Al desactivarla se cierran sus sesiones y se anulan sus enlaces (RF-28). */
    public UsuarioDto cambiarEstado(Long id, EstadoUsuario estado, Long autorId) {
        if (estado == EstadoUsuario.PENDIENTE_ACTIVACION) {
            throw new ReglaNegocioException("El estado solo puede ser ACTIVO o DESACTIVADO.");
        }
        List<Usuario> webmasters = usuarios.findByRolOrderById(Rol.WEBMASTER);
        Usuario u = usuario(id);
        if (u.getEstado() == estado) {
            return UsuarioDto.de(u);
        }
        if (estado == EstadoUsuario.DESACTIVADO) {
            comprobarQuedaWebmaster(u, autorId, webmasters, "desactivar tu propia cuenta");
            u.desactivar();
            sesiones.cerrarTodas(id);
            anularEnlaces(id);
        } else if (u.isEliminado()) {
            throw cuentaEliminada();
        } else if (u.getEstado() == EstadoUsuario.PENDIENTE_ACTIVACION) {
            throw new ReglaNegocioException("La cuenta se activa cuando la persona elige su contraseña. "
                    + "Puedes enviarle otra vez el enlace.");
        } else {
            u.reactivar();
        }
        return UsuarioDto.de(u);
    }

    /** Envia un enlace nuevo: de activacion si la cuenta esta pendiente o de cambio de contrasena si esta activa. */
    public void reenviarEnlace(Long id) {
        Usuario u = usuario(id);
        if (u.getEstado() == EstadoUsuario.DESACTIVADO) {
            throw new ReglaNegocioException("La cuenta está desactivada: actívala antes de enviar el enlace.");
        }
        enviarEnlace(u);
    }

    /** Borra la cuenta si nunca ha tenido ni hecho reservas o bloqueos; si no, hay que desactivarla (RF-28). */
    public void borrar(Long id, Long autorId) {
        List<Usuario> webmasters = usuarios.findByRolOrderById(Rol.WEBMASTER);
        Usuario u = usuario(id);
        comprobarQuedaWebmaster(u, autorId, webmasters, "borrar tu propia cuenta");
        if (reservas.existsByClienteId(id) || reservas.existsByCreadaPorId(id) || bloqueos.existsByCreadoPorId(id)) {
            throw conHistorial();
        }
        try {
            // Sus sesiones, enlaces y esperas se borran en cascada
            usuarios.delete(u);
            usuarios.flush();
        } catch (DataIntegrityViolationException e) {
            throw conHistorial(); // ha hecho una reserva entre la comprobacion y el borrado
        }
    }

    private void comprobarQuedaWebmaster(Usuario u, Long autorId, List<Usuario> webmasters, String accion) {
        if (u.getId().equals(autorId)) {
            throw new ConflictoException("No puedes " + accion + ". Pídeselo a otro webmaster.");
        }
        if (u.getRol() == Rol.WEBMASTER && u.getEstado() == EstadoUsuario.ACTIVO && webmasters.stream()
                .noneMatch(w -> !w.getId().equals(u.getId()) && w.getEstado() == EstadoUsuario.ACTIVO)) {
            throw new ConflictoException("Es el único webmaster activo: antes tiene que haber otro.");
        }
    }

    private void comprobarCorreoLibre(String email, Long propio) {
        usuarios.findByEmailIgnoreCase(email.strip())
                .filter(otro -> !otro.getId().equals(propio))
                .ifPresent(otro -> {
                    throw correoRepetido();
                });
    }

    private void guardar(Usuario u) {
        try {
            usuarios.saveAndFlush(u);
        } catch (DataIntegrityViolationException e) {
            throw correoRepetido(); // otra peticion ha usado el mismo correo a la vez
        }
    }

    private void anularEnlaces(Long id) {
        tokens.borrarDeUsuario(id);
        esperas.invalidar(id);
    }

    private void enviarEnlace(Usuario u) {
        if (u.getEstado() == EstadoUsuario.PENDIENTE_ACTIVACION) {
            correo.enviarActivacion(u.getEmail(), u.getNombre(), enlaces.crear(u.getId(), TipoToken.ACTIVACION));
        } else {
            correo.enviarRecuperacion(u.getEmail(), u.getNombre(), enlaces.crear(u.getId(), TipoToken.RECUPERACION));
        }
    }

    private Usuario usuario(Long id) {
        return usuarios.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Usuario", id));
    }

    private Usuario usuarioConDatos(Long id) {
        Usuario u = usuario(id);
        if (u.isEliminado()) {
            throw cuentaEliminada();
        }
        return u;
    }

    private static void copiarOpcionales(UsuarioPeticion p, Usuario u) {
        opcional(p.telefono(), u::setTelefono);
        opcional(p.nacionalidad(), u::setNacionalidad);
        opcional(p.paisResidencia(), u::setPaisResidencia);
        opcional(p.codigoPostal(), u::setCodigoPostal);
        opcional(p.ciudad(), u::setCiudad);
        if (p.fechaNacimiento() != null) {
            u.setFechaNacimiento(p.fechaNacimiento());
        }
    }

    /** Nulo: no se ha enviado y no cambia. Vacio: borra el dato. */
    private static void opcional(String valor, Consumer<String> campo) {
        if (valor != null) {
            campo.accept(valor.isBlank() ? null : valor.strip());
        }
    }

    /** Sin tildes ni mayusculas, para buscar. */
    private static String normalizar(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    private static ConflictoException correoRepetido() {
        return new ConflictoException("Ya existe una cuenta con ese correo.");
    }

    private static ConflictoException conHistorial() {
        return new ConflictoException("No se puede borrar porque tiene reservas o bloqueos. Desactiva la cuenta: "
                + "no podrá iniciar sesión y su historial se conservará.");
    }

    private static ReglaNegocioException cuentaEliminada() {
        return new ReglaNegocioException("Su titular eliminó esta cuenta: ya no tiene datos y no se puede modificar "
                + "ni activar.");
    }
}
