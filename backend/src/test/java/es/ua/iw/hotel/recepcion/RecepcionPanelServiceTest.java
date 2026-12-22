package es.ua.iw.hotel.recepcion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import es.ua.iw.hotel.comun.ConflictoException;
import es.ua.iw.hotel.comun.ReglaNegocioException;
import es.ua.iw.hotel.modelo.Bloqueo;
import es.ua.iw.hotel.modelo.Espacio;
import es.ua.iw.hotel.modelo.EstadoPago;
import es.ua.iw.hotel.modelo.EstadoReserva;
import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.Habitacion;
import es.ua.iw.hotel.modelo.MetodoPago;
import es.ua.iw.hotel.modelo.OrigenReserva;
import es.ua.iw.hotel.modelo.Reserva;
import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.modelo.Sala;
import es.ua.iw.hotel.modelo.TipoEspacio;
import es.ua.iw.hotel.modelo.Usuario;
import es.ua.iw.hotel.recepcion.dto.BloqueoDto;
import es.ua.iw.hotel.recepcion.dto.ClienteAlojadoDto;
import es.ua.iw.hotel.recepcion.dto.CobroDto;
import es.ua.iw.hotel.recepcion.dto.CobroPeticion;
import es.ua.iw.hotel.recepcion.dto.PanelDiaDto;
import es.ua.iw.hotel.recepcion.dto.ReservaRecepcionDetalleDto;
import es.ua.iw.hotel.repositorio.BloqueoRepository;
import es.ua.iw.hotel.repositorio.HabitacionRepository;
import es.ua.iw.hotel.repositorio.ReservaRepository;
import es.ua.iw.hotel.repositorio.SalaRepository;
import es.ua.iw.hotel.repositorio.UsuarioRepository;
import es.ua.iw.hotel.reservas.ReservaService;
import es.ua.iw.hotel.reservas.dto.ReservaDto;

/** Panel del dia, buscador de reservas, clientes alojados y cobros en recepcion (#40). */
class RecepcionPanelServiceTest {

    private final Clock reloj = Clock.fixed(Instant.parse("2026-12-10T10:00:00Z"), ZoneId.of("Europe/Madrid"));
    private final ReservaRepository reservas = mock(ReservaRepository.class);
    private final ReservaService reservaService = mock(ReservaService.class);
    private final BloqueoRepository bloqueos = mock(BloqueoRepository.class);
    private final RecepcionService recepcionService = mock(RecepcionService.class);
    private final HabitacionRepository habitaciones = mock(HabitacionRepository.class);
    private final SalaRepository salas = mock(SalaRepository.class);
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);

    private final RecepcionPanelService servicio = new RecepcionPanelService(reservas, reservaService, bloqueos,
            recepcionService, habitaciones, salas, usuarios, reloj);

    @Test
    void panelCalculaLlegadasSalidasOcupacionYBloqueosDelDia() {
        Usuario lucia = usuario(7L, "Lucía", "Martínez", "lucia@example.com", "+34 611 111 111");
        Usuario carlos = usuario(8L, "Carlos", "Navarro", "carlos@example.com", "+34 622 222 222");
        Espacio h1 = espacio(10L, TipoEspacio.HABITACION);
        Espacio h2 = espacio(11L, TipoEspacio.HABITACION);
        Espacio h3 = espacio(12L, TipoEspacio.HABITACION);

        Reserva llegada = reserva("IMP-2612-LLEGA1", lucia, h1, Instant.parse("2026-12-10T14:00:00Z"),
                Instant.parse("2026-12-12T11:00:00Z"), new BigDecimal("240.00"));
        Reserva salida = reserva("IMP-2612-SALID1", carlos, h2, Instant.parse("2026-12-08T14:00:00Z"),
                Instant.parse("2026-12-10T11:00:00Z"), new BigDecimal("200.00"));
        Bloqueo bloqueo = new Bloqueo(h3, Instant.parse("2026-12-09T14:00:00Z"), Instant.parse("2026-12-11T11:00:00Z"),
                "Avería", lucia, reloj.instant());

        when(reservas.findNoCanceladasEnRango(any(), any())).thenReturn(List.of(llegada, salida));
        when(bloqueos.findActivosEnRango(any(), any())).thenReturn(List.of(bloqueo));
        when(habitaciones.findAllByOrderByNumeroAsc()).thenReturn(List.of(habitacion(10L, true), habitacion(11L, true),
                habitacion(12L, true)));
        when(salas.findAllByOrderByNombreAsc()).thenReturn(List.of(sala(20L, true)));
        when(reservaService.aDtoPersonal(any())).thenAnswer(inv -> dtoDe(inv.getArgument(0)));
        when(recepcionService.aBloqueoDto(bloqueo)).thenReturn(new BloqueoDto(5L, 12L, TipoEspacio.HABITACION,
                "Habitación 103", OffsetDateTime.parse("2026-12-09T15:00:00+01:00"),
                OffsetDateTime.parse("2026-12-11T12:00:00+01:00"), "Avería", 7L, "Lucía Martínez",
                OffsetDateTime.parse("2026-12-10T11:00:00+01:00"), null));

        PanelDiaDto panel = servicio.panel(LocalDate.of(2026, 12, 10));

        assertThat(panel.fecha()).isEqualTo(LocalDate.of(2026, 12, 10));
        assertThat(panel.llegadas()).extracting(d -> d.reserva().localizador()).containsExactly("IMP-2612-LLEGA1");
        assertThat(panel.salidas()).extracting(d -> d.reserva().localizador()).containsExactly("IMP-2612-SALID1");
        assertThat(panel.ocupacion().habitacionesTotales()).isEqualTo(3);
        assertThat(panel.ocupacion().habitacionesOcupadas()).isEqualTo(2);
        assertThat(panel.ocupacion().habitacionesBloqueadas()).isEqualTo(1);
        assertThat(panel.bloqueos()).hasSize(1);
    }

    @Test
    void buscarReservasCombinaTodosLosFiltros() {
        Usuario lucia = usuario(7L, "Lucía", "Martínez", "lucia@example.com", "+34 611 111 111");
        Usuario carlos = usuario(8L, "Carlos", "Navarro", "carlos@example.com", "+34 622 222 222");
        Reserva r1 = reserva("IMP-2612-AAA111", lucia, espacio(10L, TipoEspacio.HABITACION),
                Instant.parse("2026-12-10T14:00:00Z"), Instant.parse("2026-12-12T11:00:00Z"),
                new BigDecimal("240.00"));
        Reserva r2 = reserva("IMP-2612-BBB222", carlos, espacio(20L, TipoEspacio.SALA),
                Instant.parse("2026-12-15T08:00:00Z"), Instant.parse("2026-12-15T12:00:00Z"),
                new BigDecimal("180.00"));
        r2.cancelar(reloj.instant());

        when(reservas.findAllParaRecepcion()).thenReturn(List.of(r1, r2));
        when(reservaService.aDtoPersonal(any())).thenAnswer(inv -> dtoDe(inv.getArgument(0)));

        List<ReservaRecepcionDetalleDto> resultado = servicio.buscarReservas("AAA", "lucía", "611",
                EstadoReserva.CONFIRMADA, LocalDate.of(2026, 12, 10), TipoEspacio.HABITACION);

        assertThat(resultado).hasSize(1);
        assertThat(resultado.getFirst().reserva().localizador()).isEqualTo("IMP-2612-AAA111");
    }

    @Test
    void clientesAlojadosAgrupaReservasYCalculaPendiente() {
        Usuario lucia = usuario(7L, "Lucía", "Martínez", "lucia@example.com", "+34 611 111 111");
        Reserva r1 = reserva("IMP-2612-AAA111", lucia, espacio(10L, TipoEspacio.HABITACION),
                Instant.parse("2026-12-09T14:00:00Z"), Instant.parse("2026-12-12T11:00:00Z"),
                new BigDecimal("300.00"));
        when(reservas.findNoCanceladasEnRango(any(), any())).thenReturn(List.of(r1));
        when(reservaService.aDtoPersonal(r1)).thenReturn(dtoDe(r1));

        List<ClienteAlojadoDto> alojados = servicio.clientesAlojados(LocalDate.of(2026, 12, 10));

        assertThat(alojados).hasSize(1);
        assertThat(alojados.getFirst().cliente().email()).isEqualTo("lucia@example.com");
        assertThat(alojados.getFirst().importePendienteTotal()).isEqualByComparingTo("300.00");
    }

    @Test
    void registrarCobroEnHotelCobraPendienteYRechazaCanceladasOExcesos() {
        Usuario lucia = usuario(7L, "Lucía", "Martínez", "lucia@example.com", "+34 611 111 111");
        Reserva r = reserva("IMP-2612-AAA111", lucia, espacio(10L, TipoEspacio.HABITACION),
                Instant.parse("2026-12-10T14:00:00Z"), Instant.parse("2026-12-12T11:00:00Z"),
                new BigDecimal("300.00"));
        r.anadirPago(MetodoPago.EN_HOTEL, reloj.instant());
        when(reservas.findByLocalizador("IMP-2612-AAA111")).thenReturn(Optional.of(r));

        assertThatThrownBy(() -> servicio.registrarCobro("IMP-2612-AAA111", new CobroPeticion(new BigDecimal("350.00"))))
                .isInstanceOf(ReglaNegocioException.class);

        // Cobro parcial de 100 EUR
        CobroDto parcial = servicio.registrarCobro("IMP-2612-AAA111", new CobroPeticion(new BigDecimal("100.00")));
        assertThat(parcial.estado()).isEqualTo(EstadoPago.PAGADO);
        assertThat(parcial.metodo()).isEqualTo(MetodoPago.EN_HOTEL);
        assertThat(parcial.totalPagado()).isEqualByComparingTo("100.00");
        assertThat(parcial.importePendiente()).isEqualByComparingTo("200.00");

        // Cobro del resto sin especificar importe
        CobroDto resto = servicio.registrarCobro("IMP-2612-AAA111", null);
        assertThat(resto.importe()).isEqualByComparingTo("200.00");
        assertThat(resto.totalPagado()).isEqualByComparingTo("300.00");
        assertThat(resto.importePendiente()).isEqualByComparingTo("0.00");

        // Ya pagada -> 409
        assertThatThrownBy(() -> servicio.registrarCobro("IMP-2612-AAA111", null))
                .isInstanceOf(ConflictoException.class);
    }

    private static Usuario usuario(Long id, String nombre, String apellidos, String email, String telefono) {
        Usuario u = BeanUtils.instantiateClass(Usuario.class);
        ReflectionTestUtils.setField(u, "id", id);
        ReflectionTestUtils.setField(u, "nombre", nombre);
        ReflectionTestUtils.setField(u, "apellidos", apellidos);
        ReflectionTestUtils.setField(u, "email", email);
        ReflectionTestUtils.setField(u, "telefono", telefono);
        ReflectionTestUtils.setField(u, "rol", Rol.CLIENTE);
        ReflectionTestUtils.setField(u, "estado", EstadoUsuario.ACTIVO);
        return u;
    }

    private static Espacio espacio(Long id, TipoEspacio tipo) {
        Espacio e = BeanUtils.instantiateClass(Espacio.class);
        ReflectionTestUtils.setField(e, "id", id);
        ReflectionTestUtils.setField(e, "tipo", tipo);
        ReflectionTestUtils.setField(e, "activo", true);
        return e;
    }

    private static Habitacion habitacion(Long id, boolean activa) {
        Habitacion h = BeanUtils.instantiateClass(Habitacion.class);
        ReflectionTestUtils.setField(h, "id", id);
        ReflectionTestUtils.setField(h, "espacio", espacio(id, TipoEspacio.HABITACION));
        return h;
    }

    private static Sala sala(Long id, boolean activa) {
        Sala s = BeanUtils.instantiateClass(Sala.class);
        ReflectionTestUtils.setField(s, "id", id);
        ReflectionTestUtils.setField(s, "espacio", espacio(id, TipoEspacio.SALA));
        return s;
    }

    private Reserva reserva(String loc, Usuario cliente, Espacio espacio, Instant inicio, Instant fin,
            BigDecimal total) {
        return new Reserva(loc, cliente, cliente, espacio, OrigenReserva.WEB, inicio, fin, 2, total, reloj.instant());
    }

    private static ReservaDto dtoDe(Reserva r) {
        OffsetDateTime ahora = OffsetDateTime.parse("2026-12-10T11:00:00+01:00");
        return new ReservaDto(r.getLocalizador(), r.getEstado(), r.getOrigen(),
                new ReservaDto.EspacioReservado(r.getEspacio().getTipo(), r.getEspacio().getId(), "Espacio", null, null),
                ahora, ahora.plusDays(1), 1, null, null, r.getPersonas(), r.getPrecioEspacio(), List.of(),
                r.getTotal(), null, ahora, true, ahora, null, null, null);
    }
}
