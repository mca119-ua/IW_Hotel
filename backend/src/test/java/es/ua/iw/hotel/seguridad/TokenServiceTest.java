package es.ua.iw.hotel.seguridad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;

import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.modelo.Sesion;
import es.ua.iw.hotel.modelo.Usuario;
import es.ua.iw.hotel.repositorio.UsuarioRepository;
import es.ua.iw.hotel.seguridad.dto.SesionInfo;
import es.ua.iw.hotel.seguridad.dto.TokenRespuesta;

/** Inicio de sesion: credenciales, cuentas no activas y token ligado a la sesion. */
class TokenServiceTest {

    private static final SecretKeySpec CLAVE = new SecretKeySpec(
            "clave-de-prueba-de-al-menos-32-bytes-para-hs256".getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    private static final Instant AHORA = Instant.parse("2026-12-03T10:00:00Z");

    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final SesionService sesiones = mock(SesionService.class);
    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder(4);
    private TokenService servicio;

    @BeforeEach
    void preparar() {
        servicio = new TokenService(usuarios, bcrypt,
                NimbusJwtEncoder.withSecretKey(CLAVE).algorithm(MacAlgorithm.HS256).build(), sesiones,
                Clock.fixed(AHORA, ZoneId.of("Europe/Madrid")));
        Sesion sesion = new Sesion(7L, "hash", "Chrome · Windows", false, AHORA, AHORA.plusSeconds(8 * 3600));
        when(sesiones.abrir(anyLong(), anyBoolean(), org.mockito.ArgumentMatchers.any()))
                .thenReturn(new SesionService.SesionAbierta("sid-secreto", sesion));
        when(sesiones.info(sesion)).thenReturn(new SesionInfo(false, sesion.getCaducaEn(), 1800L));
    }

    private void usuario(EstadoUsuario estado) {
        Usuario u = mock(Usuario.class);
        when(u.getId()).thenReturn(7L);
        when(u.getEmail()).thenReturn("lucia@example.com");
        when(u.getNombre()).thenReturn("Lucía");
        when(u.getRol()).thenReturn(Rol.CLIENTE);
        when(u.getEstado()).thenReturn(estado);
        when(u.getPasswordHash()).thenReturn(bcrypt.encode("secreta"));
        when(usuarios.findByEmailIgnoreCase("lucia@example.com")).thenReturn(Optional.of(u));
    }

    @Test
    void conCredencialesCorrectasAbreUnaSesionYElTokenLlevaSuIdentificador() {
        usuario(EstadoUsuario.ACTIVO);

        TokenRespuesta r = servicio.emitir("lucia@example.com", "secreta", false, "Chrome");

        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(CLAVE).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(token -> OAuth2TokenValidatorResult.success()); // la hora de la prueba es fija
        Jwt jwt = decoder.decode(r.accessToken());
        assertThat(jwt.getClaimAsString("sid")).isEqualTo("sid-secreto");
        assertThat(jwt.getExpiresAt()).isEqualTo(AHORA.plusSeconds(8 * 3600));
        assertThat(r.expiresIn()).isEqualTo(8 * 3600);
        assertThat(r.sesion().inactividadMaximaSegundos()).isEqualTo(1800);
        verify(sesiones).abrir(7L, false, "Chrome");
    }

    @Test
    void contrasenaIncorrectaNoAbreSesion() {
        usuario(EstadoUsuario.ACTIVO);

        assertThatThrownBy(() -> servicio.emitir("lucia@example.com", "mal", false, null))
                .isInstanceOf(CredencialesInvalidasException.class);
        verify(sesiones, never()).abrir(anyLong(), anyBoolean(), anyString());
    }

    @Test
    void unaCuentaDesactivadaOPendienteNoPuedeIniciarSesion() {
        usuario(EstadoUsuario.DESACTIVADO);
        assertThatThrownBy(() -> servicio.emitir("lucia@example.com", "secreta", false, null))
                .isInstanceOf(CredencialesInvalidasException.class);

        usuario(EstadoUsuario.PENDIENTE_ACTIVACION);
        assertThatThrownBy(() -> servicio.emitir("lucia@example.com", "secreta", false, null))
                .isInstanceOf(CredencialesInvalidasException.class)
                .hasMessage("Correo o contraseña incorrectos.");
    }

    @Test
    void unCorreoQueNoExisteDaElMismoError() {
        assertThatThrownBy(() -> servicio.emitir("nadie@example.com", "secreta", false, null))
                .isInstanceOf(CredencialesInvalidasException.class)
                .hasMessage("Correo o contraseña incorrectos.");
    }
}
