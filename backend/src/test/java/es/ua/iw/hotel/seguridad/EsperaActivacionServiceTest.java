package es.ua.iw.hotel.seguridad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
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
import org.springframework.test.util.ReflectionTestUtils;

import es.ua.iw.hotel.comun.ConflictoException;
import es.ua.iw.hotel.modelo.EsperaActivacion;
import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.modelo.Usuario;
import es.ua.iw.hotel.repositorio.EsperaActivacionRepository;
import es.ua.iw.hotel.repositorio.ReservaRepository;
import es.ua.iw.hotel.repositorio.UsuarioRepository;
import es.ua.iw.hotel.seguridad.EsperaActivacionService.EsperaNoValidaException;
import es.ua.iw.hotel.seguridad.dto.TokenRespuesta;

/** Espera de la activacion: un solo uso, caduca y no revela ni da acceso a cuentas que ya existian. */
class EsperaActivacionServiceTest {

    private static final Instant AHORA = Instant.parse("2026-12-08T10:00:00Z");

    private final EsperaActivacionRepository esperas = mock(EsperaActivacionRepository.class);
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final ReservaRepository reservas = mock(ReservaRepository.class);
    private final TokenService tokens = mock(TokenService.class);
    private final EsperaActivacionService servicio = new EsperaActivacionService(esperas, usuarios, reservas, tokens,
            Clock.fixed(AHORA, ZoneId.of("Europe/Madrid")));

    @Test
    void creaUnaEsperaGuardandoSoloElHashEInvalidaLasAnteriores() {
        String identificador = servicio.crear(4L);

        ArgumentCaptor<EsperaActivacion> guardada = ArgumentCaptor.forClass(EsperaActivacion.class);
        verify(esperas).invalidar(4L);
        verify(esperas).save(guardada.capture());
        assertThat(identificador).hasSizeGreaterThanOrEqualTo(40);
        assertThat(guardada.getValue().getIdentificadorHash()).isEqualTo(SesionService.hash(identificador));
        assertThat(guardada.getValue().getCaducaEn()).isEqualTo(AHORA.plus(EnlacesAcceso.CADUCIDAD_ACTIVACION));
    }

    @Test
    void siElCorreoYaTeniaCuentaNuncaSeActiva() {
        espera(null, AHORA.plusSeconds(60));

        assertThat(servicio.activada("abc")).isFalse();
        assertThatThrownBy(() -> servicio.canjear("abc", null)).isInstanceOf(ConflictoException.class);
    }

    @Test
    void seCanjeaPorLaSesionSoloCuandoLaCuentaEstaActivada() {
        espera(4L, AHORA.plusSeconds(60));
        cuenta(EstadoUsuario.PENDIENTE_ACTIVACION);
        assertThat(servicio.activada("abc")).isFalse();
        assertThatThrownBy(() -> servicio.canjear("abc", null)).isInstanceOf(ConflictoException.class);
        verify(esperas, never()).gastar(any());

        Usuario activa = cuenta(EstadoUsuario.ACTIVO);
        TokenRespuesta sesion = new TokenRespuesta("jwt", "Bearer", 60, null, null);
        when(tokens.abrirSesion(activa, false, "Chrome")).thenReturn(sesion);
        when(esperas.gastar(9L)).thenReturn(1, 0);
        assertThat(servicio.activada("abc")).isTrue();
        assertThat(servicio.canjear("abc", "Chrome")).isSameAs(sesion);

        // Dos peticiones a la vez: la segunda ya no la puede gastar
        assertThatThrownBy(() -> servicio.canjear("abc", "Chrome")).isInstanceOf(EsperaNoValidaException.class);
    }

    @Test
    void noDaAccesoACuentasDesactivadasDelPersonalNiConReservasDeRecepcion() {
        espera(4L, AHORA.plusSeconds(60));

        cuenta(EstadoUsuario.DESACTIVADO);
        assertThat(servicio.activada("abc")).isFalse();

        ReflectionTestUtils.setField(cuenta(EstadoUsuario.ACTIVO), "rol", Rol.RECEPCION);
        assertThat(servicio.activada("abc")).isFalse();

        cuenta(EstadoUsuario.ACTIVO);
        when(reservas.existsByClienteId(4L)).thenReturn(true);
        assertThat(servicio.activada("abc")).isFalse();
        assertThatThrownBy(() -> servicio.canjear("abc", null)).isInstanceOf(ConflictoException.class);
        verify(tokens, never()).abrirSesion(any(), anyBoolean(), any());
    }

    @Test
    void unIdentificadorCaducadoOInexistenteNoVale() {
        espera(4L, AHORA);

        assertThatThrownBy(() -> servicio.activada("abc")).isInstanceOf(EsperaNoValidaException.class);
        assertThatThrownBy(() -> servicio.canjear("otro", null)).isInstanceOf(EsperaNoValidaException.class);
    }

    private void espera(Long usuarioId, Instant caducaEn) {
        EsperaActivacion e = new EsperaActivacion(usuarioId, SesionService.hash("abc"), caducaEn);
        ReflectionTestUtils.setField(e, "id", 9L);
        when(esperas.findByIdentificadorHash(SesionService.hash("abc"))).thenReturn(Optional.of(e));
    }

    private Usuario cuenta(EstadoUsuario estado) {
        Usuario u = EnlacesAccesoTest.usuario(estado);
        when(usuarios.findById(4L)).thenReturn(Optional.of(u));
        return u;
    }
}
