package es.ua.iw.hotel.seguridad;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.ua.iw.hotel.comun.ConflictoException;
import es.ua.iw.hotel.modelo.EsperaActivacion;
import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.modelo.Usuario;
import es.ua.iw.hotel.repositorio.EsperaActivacionRepository;
import es.ua.iw.hotel.repositorio.ReservaRepository;
import es.ua.iw.hotel.repositorio.UsuarioRepository;
import es.ua.iw.hotel.seguridad.dto.TokenRespuesta;

/**
 * Registro durante una reserva (RF-39, RF-42): cada registro devuelve un identificador aleatorio con el que la
 * web sabe si la cuenta ya se ha activado, aunque el enlace se abra en otro dispositivo, y lo canjea una sola
 * vez por la sesion sin volver a pedir la contrasena.
 *
 * <p>No revela si el correo ya tenia cuenta (RNF-07): en ese caso el identificador tambien se crea, pero
 * responde siempre «sin activar».</p>
 */
@Service
@Transactional
public class EsperaActivacionService {

    private final EsperaActivacionRepository esperas;
    private final UsuarioRepository usuarios;
    private final ReservaRepository reservas;
    private final TokenService tokens;
    private final Clock reloj;
    private final SecureRandom aleatorio = new SecureRandom();

    public EsperaActivacionService(EsperaActivacionRepository esperas, UsuarioRepository usuarios,
            ReservaRepository reservas, TokenService tokens, Clock reloj) {
        this.esperas = esperas;
        this.usuarios = usuarios;
        this.reservas = reservas;
        this.tokens = tokens;
        this.reloj = reloj;
    }

    /**
     * Crea la espera e invalida las anteriores del usuario. Devuelve el identificador para la web.
     *
     * @param usuarioId cuenta pendiente de activar, o null si el correo ya tenia cuenta
     */
    public String crear(Long usuarioId) {
        Instant ahora = reloj.instant();
        esperas.borrarCaducadas(ahora);
        if (usuarioId != null) {
            esperas.invalidar(usuarioId);
        }
        byte[] bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        String identificador = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        esperas.save(new EsperaActivacion(usuarioId, SesionService.hash(identificador),
                ahora.plus(EnlacesAcceso.CADUCIDAD_ACTIVACION)));
        return identificador;
    }

    /** Si la cuenta del registro ya esta activada. */
    @Transactional(readOnly = true)
    public boolean activada(String identificador) {
        return cuentaActivada(vigente(identificador)).isPresent();
    }

    /** Canjea el identificador por una sesion de la cuenta ya activada y lo gasta. */
    public TokenRespuesta canjear(String identificador, String userAgent) {
        EsperaActivacion espera = vigente(identificador);
        Usuario u = cuentaActivada(espera)
                .orElseThrow(() -> new ConflictoException("La cuenta todavía no está activada."));
        if (esperas.gastar(espera.getId()) == 0) {
            throw new EsperaNoValidaException();
        }
        return tokens.abrirSesion(u, false, userAgent);
    }

    private EsperaActivacion vigente(String identificador) {
        return esperas.findByIdentificadorHash(SesionService.hash(identificador.strip()))
                .filter(e -> e.esValida(reloj.instant()))
                .orElseThrow(EsperaNoValidaException::new);
    }

    /**
     * Solo cuentas de cliente sin reservas. Quien se registra puede escribir el correo de otra persona: si
     * recepcion ya le habia creado la cuenta con una reserva, al activarla no se puede dar acceso a sus datos
     * a quien hizo el registro. Esa persona entra con su contrasena.
     */
    private Optional<Usuario> cuentaActivada(EsperaActivacion espera) {
        return Optional.ofNullable(espera.getUsuarioId())
                .flatMap(usuarios::findById)
                .filter(u -> u.getEstado() == EstadoUsuario.ACTIVO && u.getRol() == Rol.CLIENTE)
                .filter(u -> !reservas.existsByClienteId(u.getId()));
    }

    /** El identificador no existe, ya se ha canjeado o ha caducado. Responde 410. */
    public static class EsperaNoValidaException extends RuntimeException {

        public EsperaNoValidaException() {
            super("El registro ha caducado o ya se ha usado. Inicia sesión con tu correo y tu contraseña.");
        }
    }
}
