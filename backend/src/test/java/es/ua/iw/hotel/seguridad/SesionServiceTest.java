package es.ua.iw.hotel.seguridad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.Sesion;
import es.ua.iw.hotel.modelo.Usuario;
import es.ua.iw.hotel.repositorio.SesionRepository;
import es.ua.iw.hotel.repositorio.UsuarioRepository;

/** Reglas de las sesiones: duracion, «Recordarme», inactividad, cierre y cuenta desactivada. */
class SesionServiceTest {

    /** Reloj que se puede adelantar dentro de una prueba. */
    static final class RelojMovil extends Clock {
        Instant ahora = Instant.parse("2026-12-03T10:00:00Z");

        void avanzar(Duration d) {
            ahora = ahora.plus(d);
        }

        @Override
        public Instant instant() {
            return ahora;
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("Europe/Madrid");
        }

        @Override
        public Clock withZone(ZoneId zona) {
            return this;
        }
    }

    private final SesionRepository sesiones = mock(SesionRepository.class);
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final RelojMovil reloj = new RelojMovil();
    private SesionService servicio;
    private Sesion guardada;

    @BeforeEach
    void preparar() {
        servicio = new SesionService(sesiones, usuarios, reloj, Duration.ofHours(8), Duration.ofDays(30),
                Duration.ofMinutes(30));
        when(sesiones.save(any(Sesion.class))).thenAnswer(inv -> guardada = inv.getArgument(0));
        when(sesiones.findByTokenHash(any())).thenAnswer(inv -> Optional.ofNullable(guardada)
                .filter(s -> s.getTokenHash().equals(inv.getArgument(0))));
        Usuario activo = usuario(EstadoUsuario.ACTIVO);
        when(usuarios.findById(7L)).thenReturn(Optional.of(activo));
    }

    static Usuario usuario(EstadoUsuario estado) {
        Usuario u = mock(Usuario.class);
        when(u.getEstado()).thenReturn(estado);
        return u;
    }

    @Test
    void alAbrirSeGuardaSoloElHashYElDispositivo() {
        var abierta = servicio.abrir(7L, false, "Mozilla/5.0 (Windows NT 10.0) Chrome/120.0 Safari/537.36");

        assertThat(abierta.sid()).hasSizeGreaterThan(30);
        assertThat(guardada.getTokenHash()).isEqualTo(SesionService.hash(abierta.sid())).isNotEqualTo(abierta.sid());
        assertThat(guardada.getDispositivo()).isEqualTo("Chrome · Windows");
        assertThat(guardada.getCaducaEn()).isEqualTo(reloj.ahora.plus(Duration.ofHours(8)));
        assertThat(servicio.info(guardada).inactividadMaximaSegundos()).isEqualTo(1800);
    }

    @Test
    void conRecordarmeDura30DiasYNoCaducaPorInactividad() {
        String sid = servicio.abrir(7L, true, null).sid();

        assertThat(guardada.getCaducaEn()).isEqualTo(reloj.ahora.plus(Duration.ofDays(30)));
        assertThat(servicio.info(guardada).inactividadMaximaSegundos()).isNull();
        reloj.avanzar(Duration.ofDays(2));
        assertThat(servicio.validar(sid)).isTrue();
        reloj.avanzar(Duration.ofDays(29));
        assertThat(servicio.validar(sid)).isFalse();
    }

    @Test
    void sinRecordarmeSeCierraTrasLaInactividadMaxima() {
        String sid = servicio.abrir(7L, false, null).sid();

        reloj.avanzar(Duration.ofMinutes(20));
        assertThat(servicio.validar(sid)).isTrue(); // la actividad renueva el plazo
        reloj.avanzar(Duration.ofMinutes(25));
        assertThat(servicio.validar(sid)).isTrue();
        reloj.avanzar(Duration.ofMinutes(31));
        assertThat(servicio.validar(sid)).isFalse();
        assertThat(guardada.getCerradaEn()).isNotNull();
    }

    @Test
    void unaSesionCerradaYaNoVale() {
        String sid = servicio.abrir(7L, false, null).sid();

        servicio.cerrar(sid);

        assertThat(servicio.validar(sid)).isFalse();
    }

    @Test
    void siLaCuentaDejaDeEstarActivaLaSesionSeCierra() {
        String sid = servicio.abrir(7L, false, null).sid();
        Usuario desactivado = usuario(EstadoUsuario.DESACTIVADO);
        when(usuarios.findById(7L)).thenReturn(Optional.of(desactivado));

        assertThat(servicio.validar(sid)).isFalse();
        assertThat(guardada.getCerradaEn()).isNotNull();
    }

    @Test
    void unIdentificadorDesconocidoONuloNoVale() {
        assertThat(servicio.validar("no-existe")).isFalse();
        assertThat(servicio.validar(null)).isFalse();
    }

    @Test
    void laActividadSeGuardaComoMuchoCadaMinuto() {
        String sid = servicio.abrir(7L, false, null).sid();
        Instant inicio = guardada.getUltimaActividad();

        reloj.avanzar(Duration.ofSeconds(30));
        servicio.validar(sid);
        assertThat(guardada.getUltimaActividad()).isEqualTo(inicio);

        reloj.avanzar(Duration.ofSeconds(40));
        servicio.validar(sid);
        assertThat(guardada.getUltimaActividad()).isEqualTo(reloj.ahora);
    }

    @Test
    void cerrarTodasDelegaEnElRepositorio() {
        when(sesiones.cerrarTodas(7L, reloj.ahora)).thenReturn(2);

        assertThat(servicio.cerrarTodas(7L)).isEqualTo(2);
        verify(sesiones).cerrarTodas(7L, reloj.ahora);
    }

    @Test
    void lasSesionesSeIdentificanConValoresDistintos() {
        String a = servicio.abrir(7L, false, null).sid();
        String b = servicio.abrir(7L, false, null).sid();
        assertThat(a).isNotEqualTo(b);
    }
}
