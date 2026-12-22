package es.ua.iw.hotel.seguridad;

import java.time.Clock;
import java.time.Instant;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.Usuario;
import es.ua.iw.hotel.repositorio.UsuarioRepository;
import es.ua.iw.hotel.seguridad.dto.TokenRespuesta;
import es.ua.iw.hotel.seguridad.dto.UsuarioActual;

/**
 * Inicio de sesion: comprueba el correo y la contrasena de un usuario activo, abre una sesion y emite
 * un token JWT ligado a ella (claim «sid»). El token caduca a la vez que la sesion.
 */
@Service
public class TokenService {

    static final String EMISOR = "hotel-imperial";

    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final SesionService sesiones;
    private final Clock reloj;
    /** Hash de una contrasena cualquiera: se compara cuando el correo no existe, para tardar lo mismo. */
    private final String hashFicticio;

    public TokenService(UsuarioRepository usuarios, PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder,
            SesionService sesiones, Clock reloj) {
        this.usuarios = usuarios;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.sesiones = sesiones;
        this.reloj = reloj;
        this.hashFicticio = passwordEncoder.encode(java.util.UUID.randomUUID().toString());
    }

    /**
     * @param recordar  «Recordarme 30 días»: la sesion dura 30 dias y no se cierra por inactividad
     * @param userAgent cabecera User-Agent, para describir el dispositivo de la sesion
     */
    @Transactional
    public TokenRespuesta emitir(String email, String password, boolean recordar, String userAgent) {
        Usuario u = usuarios.findByEmailIgnoreCase(email.trim()).orElse(null);
        String hash = u == null || u.getPasswordHash() == null ? hashFicticio : u.getPasswordHash();
        boolean coincide = passwordEncoder.matches(password, hash);
        if (u == null || u.getPasswordHash() == null || !coincide || u.getEstado() != EstadoUsuario.ACTIVO) {
            throw new CredencialesInvalidasException();
        }
        return abrirSesion(u, recordar, userAgent);
    }

    /** Abre una sesion de un usuario activo ya identificado y emite su token. */
    @Transactional
    public TokenRespuesta abrirSesion(Usuario u, boolean recordar, String userAgent) {
        SesionService.SesionAbierta abierta = sesiones.abrir(u.getId(), recordar, userAgent);
        Instant ahora = reloj.instant();
        Instant caduca = abierta.sesion().getCaducaEn();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(EMISOR)
                .subject(u.getId().toString())
                .issuedAt(ahora)
                .expiresAt(caduca)
                .claim("email", u.getEmail())
                .claim("nombre", u.getNombre())
                .claim("rol", u.getRol().name())
                .claim(SesionValidador.CLAIM_SESION, abierta.sid())
                .build();
        JwsHeader cabecera = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(cabecera, claims)).getTokenValue();
        long segundos = Math.max(0, caduca.getEpochSecond() - ahora.getEpochSecond());
        return new TokenRespuesta(token, "Bearer", segundos, UsuarioActual.de(u), sesiones.info(abierta.sesion()));
    }
}
