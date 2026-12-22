package es.ua.iw.hotel.seguridad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.BeanUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.modelo.TipoToken;
import es.ua.iw.hotel.modelo.TokenAcceso;
import es.ua.iw.hotel.modelo.Usuario;
import es.ua.iw.hotel.repositorio.EsperaActivacionRepository;
import es.ua.iw.hotel.repositorio.TokenAccesoRepository;
import es.ua.iw.hotel.repositorio.UsuarioRepository;

/** Enlaces de un solo uso: se guarda el hash, caducan, se gastan y activan la cuenta o cierran las sesiones. */
class EnlacesAccesoTest {

    private final Clock reloj = Clock.fixed(Instant.parse("2026-12-08T10:00:00Z"), ZoneId.of("Europe/Madrid"));
    private final TokenAccesoRepository tokens = mock(TokenAccesoRepository.class);
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final SesionService sesiones = mock(SesionService.class);
    private final EsperaActivacionRepository esperas = mock(EsperaActivacionRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final EnlacesAcceso enlaces = new EnlacesAcceso(tokens, usuarios, sesiones, esperas, encoder, reloj);

    @Test
    void creaUnEnlaceGuardandoSoloSuHashEInvalidaLosAnteriores() {
        String token = enlaces.crear(4L, TipoToken.RECUPERACION);

        ArgumentCaptor<TokenAcceso> guardado = ArgumentCaptor.forClass(TokenAcceso.class);
        verify(tokens).invalidar(4L, TipoToken.RECUPERACION);
        verify(tokens).save(guardado.capture());
        assertThat(token).hasSizeGreaterThanOrEqualTo(40);
        assertThat(ReflectionTestUtils.getField(guardado.getValue(), "tokenHash")).isEqualTo(SesionService.hash(token));
        assertThat(guardado.getValue().getCaducaEn()).isEqualTo(reloj.instant().plus(EnlacesAcceso.CADUCIDAD_RECUPERACION));
    }

    @Test
    void conElEnlaceDeActivacionSeEligeLaContrasenaYSeActivaLaCuenta() {
        Usuario u = usuario(EstadoUsuario.PENDIENTE_ACTIVACION);
        TokenAcceso t = enlace("abc", TipoToken.ACTIVACION, reloj.instant().plusSeconds(3600), u);
        when(encoder.encode("Imperial2027!")).thenReturn("$2a$hash");

        enlaces.elegirContrasena("abc", "Imperial2027!");

        assertThat(u.getEstado()).isEqualTo(EstadoUsuario.ACTIVO);
        assertThat(u.isEmailConfirmado()).isTrue();
        assertThat(u.getPasswordHash()).isEqualTo("$2a$hash");
        assertThat(t.isUsado()).isTrue();
        verify(sesiones, never()).cerrarTodas(any());
        verify(esperas, never()).invalidar(any()); // la web que espera la activacion aun la tiene que canjear
    }

    @Test
    void cambiarLaContrasenaConElEnlaceCierraTodasLasSesiones() {
        Usuario u = usuario(EstadoUsuario.ACTIVO);
        enlace("abc", TipoToken.RECUPERACION, reloj.instant().plusSeconds(60), u);

        enlaces.elegirContrasena("abc", "Imperial2027!");

        verify(sesiones).cerrarTodas(4L);
        verify(esperas).invalidar(4L);
    }

    @Test
    void activarCuentaSoloAdmiteEnlacesDeActivacionYActivaAlCliente() {
        Usuario u = usuario(EstadoUsuario.PENDIENTE_ACTIVACION);
        TokenAcceso tAct = enlace("act", TipoToken.ACTIVACION, reloj.instant().plusSeconds(3600), u);
        enlace("rec", TipoToken.RECUPERACION, reloj.instant().plusSeconds(60), u);
        when(encoder.encode("Imperial2027!")).thenReturn("$2a$hash");

        assertThatThrownBy(() -> enlaces.activarCuenta("rec", "Imperial2027!"))
                .isInstanceOf(EnlacesAcceso.EnlaceNoValidoException.class);

        enlaces.activarCuenta("act", "Imperial2027!");

        assertThat(u.getEstado()).isEqualTo(EstadoUsuario.ACTIVO);
        assertThat(u.isEmailConfirmado()).isTrue();
        assertThat(u.getPasswordHash()).isEqualTo("$2a$hash");
        assertThat(tAct.isUsado()).isTrue();
        verify(sesiones, never()).cerrarTodas(any());
    }

    @Test
    void restablecerContrasenaSoloAdmiteEnlacesDeRecuperacionYCierraSesiones() {
        Usuario u = usuario(EstadoUsuario.ACTIVO);
        enlace("act", TipoToken.ACTIVACION, reloj.instant().plusSeconds(3600), u);
        TokenAcceso tRec = enlace("rec", TipoToken.RECUPERACION, reloj.instant().plusSeconds(60), u);
        when(encoder.encode("Nueva2027!")).thenReturn("$2a$nueva");

        assertThatThrownBy(() -> enlaces.restablecerContrasena("act", "Nueva2027!"))
                .isInstanceOf(EnlacesAcceso.EnlaceNoValidoException.class);

        enlaces.restablecerContrasena("rec", "Nueva2027!");

        assertThat(u.getPasswordHash()).isEqualTo("$2a$nueva");
        assertThat(tRec.isUsado()).isTrue();
        verify(sesiones).cerrarTodas(4L);
    }

    @Test
    void unEnlaceCaducadoUsadoODeUnaCuentaDesactivadaNoVale() {
        Usuario u = usuario(EstadoUsuario.ACTIVO);
        enlace("caducado", TipoToken.RECUPERACION, reloj.instant().minusSeconds(1), u);
        enlace("usado", TipoToken.RECUPERACION, reloj.instant().plusSeconds(60), u).marcarUsado();
        enlace("desactivada", TipoToken.RECUPERACION, reloj.instant().plusSeconds(60), usuario(5L, EstadoUsuario.DESACTIVADO));
        enlace("act-caducado", TipoToken.ACTIVACION, reloj.instant().minusSeconds(1), usuario(6L, EstadoUsuario.PENDIENTE_ACTIVACION));
        enlace("act-usado", TipoToken.ACTIVACION, reloj.instant().plusSeconds(60), usuario(7L, EstadoUsuario.PENDIENTE_ACTIVACION))
                .marcarUsado();

        for (String token : new String[] { "caducado", "usado", "desactivada", "inexistente" }) {
            assertThat(enlaces.comprobar(token)).isEmpty();
            assertThatThrownBy(() -> enlaces.elegirContrasena(token, "Imperial2027!"))
                    .isInstanceOf(EnlacesAcceso.EnlaceNoValidoException.class);
            assertThatThrownBy(() -> enlaces.restablecerContrasena(token, "Imperial2027!"))
                    .isInstanceOf(EnlacesAcceso.EnlaceNoValidoException.class);
        }
        for (String token : new String[] { "act-caducado", "act-usado", "inexistente" }) {
            assertThatThrownBy(() -> enlaces.activarCuenta(token, "Imperial2027!"))
                    .isInstanceOf(EnlacesAcceso.EnlaceNoValidoException.class);
        }
    }

    private TokenAcceso enlace(String token, TipoToken tipo, Instant caduca, Usuario u) {
        TokenAcceso t = new TokenAcceso(u.getId(), SesionService.hash(token), tipo, caduca);
        when(tokens.findByTokenHash(SesionService.hash(token))).thenReturn(Optional.of(t));
        when(usuarios.findById(u.getId())).thenReturn(Optional.of(u));
        return t;
    }

    static Usuario usuario(EstadoUsuario estado) {
        return usuario(4L, estado);
    }

    static Usuario usuario(Long id, EstadoUsuario estado) {
        Usuario u = BeanUtils.instantiateClass(Usuario.class);
        ReflectionTestUtils.setField(u, "id", id);
        ReflectionTestUtils.setField(u, "nombre", "Lucía");
        ReflectionTestUtils.setField(u, "apellidos", "Martínez");
        ReflectionTestUtils.setField(u, "email", "lucia@example.com");
        ReflectionTestUtils.setField(u, "rol", Rol.CLIENTE);
        ReflectionTestUtils.setField(u, "estado", estado);
        return u;
    }
}
