package es.ua.iw.hotel.seguridad;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.TipoToken;
import es.ua.iw.hotel.modelo.TokenAcceso;
import es.ua.iw.hotel.modelo.Usuario;
import es.ua.iw.hotel.repositorio.EsperaActivacionRepository;
import es.ua.iw.hotel.repositorio.TokenAccesoRepository;
import es.ua.iw.hotel.repositorio.UsuarioRepository;

/**
 * Enlaces de un solo uso con caducidad para elegir la contrasena (CU-17): al activar la cuenta (24 h)
 * o para cambiarla o recuperarla (15 min). Se guarda solo el hash del token; el token va en el enlace
 * del correo y nunca se envia una contrasena (RF-06).
 *
 * <p>Lo usan el cambio de contrasena del perfil (#42), el registro y la activacion (#13) y la
 * recuperacion de la contrasena olvidada (#14): solo tienen que crear el enlace y enviarlo por correo.
 * Elegir la contrasena con el enlace es comun a todos ({@code POST /api/v1/auth/contrasena}).</p>
 */
@Service
@Transactional
public class EnlacesAcceso {

    public static final Duration CADUCIDAD_ACTIVACION = Duration.ofHours(24);
    public static final Duration CADUCIDAD_RECUPERACION = Duration.ofMinutes(15);

    private final TokenAccesoRepository tokens;
    private final UsuarioRepository usuarios;
    private final SesionService sesiones;
    private final EsperaActivacionRepository esperas;
    private final PasswordEncoder encoder;
    private final Clock reloj;
    private final SecureRandom aleatorio = new SecureRandom();

    public EnlacesAcceso(TokenAccesoRepository tokens, UsuarioRepository usuarios, SesionService sesiones,
            EsperaActivacionRepository esperas, PasswordEncoder encoder, Clock reloj) {
        this.tokens = tokens;
        this.usuarios = usuarios;
        this.sesiones = sesiones;
        this.esperas = esperas;
        this.encoder = encoder;
        this.reloj = reloj;
    }

    /** Crea un enlace nuevo e invalida los anteriores del mismo tipo. Devuelve el token para el correo. */
    public String crear(Long usuarioId, TipoToken tipo) {
        tokens.invalidar(usuarioId, tipo);
        byte[] bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Duration caducidad = tipo == TipoToken.ACTIVACION ? CADUCIDAD_ACTIVACION : CADUCIDAD_RECUPERACION;
        tokens.save(new TokenAcceso(usuarioId, SesionService.hash(token), tipo, reloj.instant().plus(caducidad)));
        return token;
    }

    /** El enlace, si existe, no se ha usado, no ha caducado y su cuenta no esta desactivada. */
    @Transactional(readOnly = true)
    public Optional<EnlaceVigente> comprobar(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        Instant ahora = reloj.instant();
        return tokens.findByTokenHash(SesionService.hash(token.strip()))
                .filter(t -> t.esValido(ahora))
                .flatMap(t -> usuarios.findById(t.getUsuarioId())
                        .filter(u -> u.getEstado() != EstadoUsuario.DESACTIVADO)
                        .map(u -> new EnlaceVigente(t, u)));
    }

    /**
     * Guarda la contrasena elegida desde el enlace y lo gasta. Confirma el correo y activa la cuenta
     * pendiente; si es un cambio o una recuperacion, cierra todas las sesiones abiertas (CU-17).
     */
    public Usuario elegirContrasena(String token, String password) {
        return consumir(token, password, null);
    }

    /**
     * Activa una cuenta con un enlace de tipo {@link TipoToken#ACTIVACION}: guarda la contrasena
     * cifrada (BCrypt), confirma el correo y pasa la cuenta a {@link EstadoUsuario#ACTIVO}.
     */
    public Usuario activarCuenta(String token, String password) {
        return consumir(token, password, TipoToken.ACTIVACION);
    }

    /**
     * Cambia la contrasena con un enlace de tipo {@link TipoToken#RECUPERACION}: la guarda cifrada
     * (BCrypt), gasta el enlace y cierra todas las sesiones abiertas del usuario (CU-17, RF-31).
     */
    public Usuario restablecerContrasena(String token, String password) {
        return consumir(token, password, TipoToken.RECUPERACION);
    }

    private Usuario consumir(String token, String password, TipoToken tipoEsperado) {
        EnlaceVigente enlace = comprobar(token)
                .filter(e -> tipoEsperado == null || e.token().getTipo() == tipoEsperado)
                .orElseThrow(EnlaceNoValidoException::new);
        Usuario u = enlace.usuario();
        u.fijarContrasena(encoder.encode(password));
        enlace.token().marcarUsado();
        tokens.invalidar(u.getId(), enlace.token().getTipo());
        if (enlace.token().getTipo() == TipoToken.RECUPERACION) {
            sesiones.cerrarTodas(u.getId());
            esperas.invalidar(u.getId());
        }
        return u;
    }

    public record EnlaceVigente(TokenAcceso token, Usuario usuario) {
    }

    /** El enlace no existe, ya se uso o ha caducado. Responde 410. */
    public static class EnlaceNoValidoException extends RuntimeException {

        public EnlaceNoValidoException() {
            super("El enlace no es válido: ha caducado o ya se ha usado. Pide uno nuevo.");
        }
    }
}
