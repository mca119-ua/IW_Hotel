package es.ua.iw.hotel.seguridad;

import java.time.Duration;
import java.time.Instant;

import org.springframework.beans.factory.annotation.Value;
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

/** Emite tokens JWT a partir del correo y la contrasena de un usuario activo. */
@Service
public class TokenService {

    static final String EMISOR = "hotel-imperial";

    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final Duration duracion;
    /** Hash de una contrasena cualquiera: se compara cuando el correo no existe, para tardar lo mismo. */
    private final String hashFicticio;

    public TokenService(UsuarioRepository usuarios, PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder,
            @Value("${hotel.jwt.duracion:PT1H}") Duration duracion) {
        this.usuarios = usuarios;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.duracion = duracion;
        this.hashFicticio = passwordEncoder.encode(java.util.UUID.randomUUID().toString());
    }

    @Transactional(readOnly = true)
    public TokenRespuesta emitir(String email, String password) {
        Usuario u = usuarios.findByEmailIgnoreCase(email.trim()).orElse(null);
        String hash = u == null || u.getPasswordHash() == null ? hashFicticio : u.getPasswordHash();
        boolean coincide = passwordEncoder.matches(password, hash);
        if (u == null || u.getPasswordHash() == null || !coincide || u.getEstado() != EstadoUsuario.ACTIVO) {
            throw new CredencialesInvalidasException();
        }

        Instant ahora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(EMISOR)
                .subject(u.getId().toString())
                .issuedAt(ahora)
                .expiresAt(ahora.plus(duracion))
                .claim("email", u.getEmail())
                .claim("nombre", u.getNombre())
                .claim("rol", u.getRol().name())
                .build();
        JwsHeader cabecera = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(cabecera, claims)).getTokenValue();
        return new TokenRespuesta(token, "Bearer", duracion.toSeconds(), UsuarioActual.de(u));
    }
}
