package es.ua.iw.hotel.reservas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import es.ua.iw.hotel.catalogo.DatosEspacios;
import es.ua.iw.hotel.comun.ConflictoException;
import es.ua.iw.hotel.comun.OcupacionEspacios;
import es.ua.iw.hotel.comun.RecursoNoEncontradoException;
import es.ua.iw.hotel.comun.ReglaNegocioException;
import es.ua.iw.hotel.correo.ServicioCorreo.DatosReserva;
import es.ua.iw.hotel.disponibilidad.PeriodoReserva;
import es.ua.iw.hotel.modelo.Espacio;
import es.ua.iw.hotel.modelo.EstadoPago;
import es.ua.iw.hotel.modelo.EstadoReserva;
import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.Habitacion;
import es.ua.iw.hotel.modelo.MetodoPago;
import es.ua.iw.hotel.modelo.NivelTemporada;
import es.ua.iw.hotel.modelo.OrigenReserva;
import es.ua.iw.hotel.modelo.Pago;
import es.ua.iw.hotel.modelo.Reserva;
import es.ua.iw.hotel.modelo.Sala;
import es.ua.iw.hotel.modelo.Suplemento;
import es.ua.iw.hotel.modelo.Temporada;
import es.ua.iw.hotel.modelo.TemporadaPeriodo;
import es.ua.iw.hotel.modelo.TipoEspacio;
import es.ua.iw.hotel.modelo.TipoHabitacion;
import es.ua.iw.hotel.modelo.UnidadSuplemento;
import es.ua.iw.hotel.modelo.Usuario;
import es.ua.iw.hotel.repositorio.HabitacionRepository;
import es.ua.iw.hotel.repositorio.ReservaRepository;
import es.ua.iw.hotel.repositorio.SalaRepository;
import es.ua.iw.hotel.repositorio.SuplementoRepository;
import es.ua.iw.hotel.repositorio.TemporadaPeriodoRepository;
import es.ua.iw.hotel.repositorio.TipoHabitacionRepository;
import es.ua.iw.hotel.repositorio.UsuarioRepository;
import es.ua.iw.hotel.pagos.Tpvv;
import es.ua.iw.hotel.pagos.TpvvException;
import es.ua.iw.hotel.reservas.dto.ModificacionPeticion;
import es.ua.iw.hotel.reservas.dto.ModificacionReserva;
import es.ua.iw.hotel.reservas.dto.ReservaDto;
import es.ua.iw.hotel.reservas.dto.ReservaPeticion;

/** Reglas de la reserva web: disponibilidad, precio congelado, suplementos, plazas y cancelacion. */
class ReservaServiceTest {

    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-08T10:00:00Z"), PeriodoReserva.ZONA_HOTEL);
    private static final Temporada MEDIA = new Temporada(NivelTemporada.MEDIA, "Temporada media");
    private static final Temporada ALTA = new Temporada(NivelTemporada.ALTA, "Temporada alta");
    private static final List<TemporadaPeriodo> PERIODOS = List.of(
            new TemporadaPeriodo(MEDIA, LocalDate.of(2027, 4, 1), LocalDate.of(2027, 6, 30)),
            new TemporadaPeriodo(ALTA, LocalDate.of(2027, 7, 1), LocalDate.of(2027, 8, 31)));

    private final ReservaRepository reservas = mock(ReservaRepository.class);
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final TipoHabitacionRepository tipos = mock(TipoHabitacionRepository.class);
    private final HabitacionRepository habitaciones = mock(HabitacionRepository.class);
    private final SalaRepository salas = mock(SalaRepository.class);
    private final SuplementoRepository suplementos = mock(SuplementoRepository.class);
    private final TemporadaPeriodoRepository periodos = mock(TemporadaPeriodoRepository.class);
    private final DatosEspacios datos = mock(DatosEspacios.class);
    private final OcupacionEspacios ocupacion = mock(OcupacionEspacios.class);
    private final ApplicationEventPublisher eventos = mock(ApplicationEventPublisher.class);

    private final Tpvv tpvv = mock(Tpvv.class);

    private final ReservaService servicio = new ReservaService(reservas, usuarios, tipos, habitaciones, salas,
            suplementos, periodos, datos, ocupacion, eventos, tpvv, RELOJ);

    private final Usuario lucia = usuario(7L, EstadoUsuario.ACTIVO);
    private final TipoHabitacion doble = conId(new TipoHabitacion("Doble superior", "Con vistas"), 2L);
    private final Habitacion h101 = habitacion(10L, 101, 2);
    private final Habitacion h102 = habitacion(11L, 102, 2);
    private final Suplemento desayuno = suplemento(2L, TipoEspacio.HABITACION, "Alojamiento y desayuno", "24.00",
            UnidadSuplemento.NOCHE);
    private final Suplemento cena = suplemento(3L, TipoEspacio.HABITACION, "Media pensión", "60.00",
            UnidadSuplemento.NOCHE);
    private final Suplemento catering = suplemento(6L, TipoEspacio.SALA, "Con cátering", "12.00",
            UnidadSuplemento.PERSONA);
    private final Suplemento asistentes = suplemento(7L, TipoEspacio.SALA, "Con asistentes", "25.00",
            UnidadSuplemento.HORA);
    private final Sala atlantico = sala(30L, "Sala Atlántico", 40);

    @BeforeEach
    void preparar() {
        when(usuarios.findById(7L)).thenReturn(Optional.of(lucia));
        when(tipos.findById(2L)).thenReturn(Optional.of(doble));
        when(habitaciones.findAllByOrderByNumeroAsc()).thenReturn(List.of(h101, h102));
        when(habitaciones.findById(10L)).thenReturn(Optional.of(h101));
        when(habitaciones.findById(11L)).thenReturn(Optional.of(h102));
        when(salas.findById(30L)).thenReturn(Optional.of(atlantico));
        when(periodos.findSolapados(any(), any())).thenReturn(PERIODOS);
        when(datos.preciosDeTipos(List.of(2L))).thenReturn(Map.of(2L, Map.of(
                NivelTemporada.MEDIA, new BigDecimal("95.00"), NivelTemporada.ALTA, new BigDecimal("125.00"))));
        when(datos.preciosDeSalas(List.of(30L))).thenReturn(Map.of(30L, Map.of(
                NivelTemporada.MEDIA, new BigDecimal("50.00"), NivelTemporada.ALTA, new BigDecimal("70.00"))));
        when(suplementos.findAllById(any())).thenAnswer(inv -> {
            List<Long> ids = List.copyOf((java.util.Collection<Long>) inv.getArgument(0));
            return List.of(desayuno, cena, catering, asistentes).stream().filter(s -> ids.contains(s.getId())).toList();
        });
        when(ocupacion.ocupados(any(), any())).thenReturn(Set.of());
        when(reservas.saveAndFlush(any(Reserva.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    // ───────────── Habitaciones ─────────────

    @Test
    void reservaUnaHabitacionLibreConElPrecioDeCadaNocheYElRegimen() {
        when(ocupacion.ocupados(any(), any())).thenReturn(Set.of(10L)); // la 101 esta ocupada

        // 29 y 30 de junio en temporada media (95) y 1 de julio en alta (125); desayuno 24 x 3 noches
        ReservaDto r = servicio.crear(habitacion(LocalDate.of(2027, 6, 29), LocalDate.of(2027, 7, 2), 2, 2L), 7L);

        assertThat(r.localizador()).matches("IMP-2612-[A-Z2-9]{6}");
        assertThat(r.estado()).isEqualTo(EstadoReserva.CONFIRMADA);
        assertThat(r.origen()).isEqualTo(OrigenReserva.WEB);
        assertThat(r.espacio().nombre()).isEqualTo("Habitación 102");
        assertThat(r.espacio().tipoHabitacion()).isEqualTo("Doble superior");
        assertThat(r.noches()).isEqualTo(3);
        assertThat(r.inicio()).isEqualTo(OffsetDateTime.parse("2027-06-29T15:00:00+02:00"));
        assertThat(r.fin()).isEqualTo(OffsetDateTime.parse("2027-07-02T12:00:00+02:00"));
        assertThat(r.precioEspacio()).isEqualByComparingTo("315.00");
        assertThat(r.suplementos()).singleElement().satisfies(l -> {
            assertThat(l.cantidad()).isEqualTo(3);
            assertThat(l.importe()).isEqualByComparingTo("72.00");
        });
        assertThat(r.total()).isEqualByComparingTo("387.00");
        assertThat(r.pago().metodo()).isEqualTo(MetodoPago.EN_HOTEL);
        assertThat(r.pago().estado()).isEqualTo(EstadoPago.PENDIENTE);
        assertThat(r.pago().importe()).isEqualByComparingTo("387.00");
        assertThat(r.cancelableHasta()).isEqualTo(OffsetDateTime.parse("2027-06-27T15:00:00+02:00"));
        assertThat(r.sePuedeCancelar()).isTrue();

        verify(ocupacion).bloquear(List.of(10L, 11L));
        ArgumentCaptor<AvisoReserva> aviso = ArgumentCaptor.forClass(AvisoReserva.class);
        verify(eventos).publishEvent(aviso.capture());
        assertThat(aviso.getValue().tipo()).isEqualTo(AvisoReserva.Tipo.CONFIRMADA);
        assertThat(aviso.getValue().datos().localizador()).isEqualTo(r.localizador());
        assertThat(aviso.getValue().datos().periodo()).contains("29/06/2027", "02/07/2027", "3 noches");
    }

    @Test
    void sinHabitacionesLibresDelTipoDevuelveConflicto() {
        when(ocupacion.ocupados(any(), any())).thenReturn(Set.of(10L, 11L));

        assertThatThrownBy(() -> servicio.crear(habitacion(LocalDate.of(2027, 6, 29), LocalDate.of(2027, 7, 2), 2), 7L))
                .isInstanceOf(ConflictoException.class).hasMessageContaining("No quedan habitaciones");
        verify(reservas, never()).saveAndFlush(any());
        verify(eventos, never()).publishEvent(any());
    }

    @Test
    void masHuespedesQuePlazasIncumpleUnaRegla() {
        assertThatThrownBy(() -> servicio.crear(habitacion(LocalDate.of(2027, 6, 29), LocalDate.of(2027, 7, 2), 3), 7L))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("como máximo 2 huéspedes");
    }

    @Test
    void lasFechasPasadasOAlRevesSeRechazan() {
        assertThatThrownBy(() -> servicio.crear(habitacion(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 3), 2), 7L))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("pasada");
        assertThatThrownBy(() -> servicio.crear(habitacion(LocalDate.of(2027, 7, 2), LocalDate.of(2027, 7, 1), 2), 7L))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("posterior");
    }

    @Test
    void unaCuentaSinActivarNoPuedeReservar() {
        Usuario pendiente = usuario(8L, EstadoUsuario.PENDIENTE_ACTIVACION);
        when(usuarios.findById(8L)).thenReturn(Optional.of(pendiente));

        assertThatThrownBy(() -> servicio.crear(habitacion(LocalDate.of(2027, 6, 29), LocalDate.of(2027, 7, 2), 2), 8L))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("no está activada");
    }

    @Test
    void elTipoDeHabitacionOElSuplementoInexistentesDevuelven404() {
        ReservaPeticion tipoInexistente = new ReservaPeticion(99L, null, LocalDate.of(2027, 6, 29),
                LocalDate.of(2027, 7, 2), null, null, null, null, 2, null, null);
        assertThatThrownBy(() -> servicio.crear(tipoInexistente, 7L)).isInstanceOf(RecursoNoEncontradoException.class);

        assertThatThrownBy(() -> servicio.crear(habitacion(LocalDate.of(2027, 6, 29), LocalDate.of(2027, 7, 2), 2, 99L), 7L))
                .isInstanceOf(RecursoNoEncontradoException.class).hasMessageContaining("Suplemento 99");
    }

    @Test
    void enUnaHabitacionSoloSeEligeUnRegimenYNingunServicioDeSala() {
        assertThatThrownBy(() -> servicio.crear(habitacion(LocalDate.of(2027, 6, 29), LocalDate.of(2027, 7, 2), 2, 2L, 3L), 7L))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("un solo régimen");
        assertThatThrownBy(() -> servicio.crear(habitacion(LocalDate.of(2027, 6, 29), LocalDate.of(2027, 7, 2), 2, 6L), 7L))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("no es para habitaciones");
    }

    // ───────────── Salas ─────────────

    @Test
    void reservaUnaSalaPorHorasConCateringPorPersona() {
        // 10 de julio (alta, 70 €/h) de 09:00 a 13:00 = 280; catering 12 x 20 personas = 240
        ReservaDto r = servicio.crear(sala(LocalDate.of(2027, 7, 10), "09:00", "13:00", false, 20, 6L), 7L);

        assertThat(r.espacio().nombre()).isEqualTo("Sala Atlántico");
        assertThat(r.horas()).isEqualTo(4);
        assertThat(r.diaCompleto()).isFalse();
        assertThat(r.precioEspacio()).isEqualByComparingTo("280.00");
        assertThat(r.suplementos().getFirst().cantidad()).isEqualTo(20);
        assertThat(r.total()).isEqualByComparingTo("520.00");
        verify(ocupacion).bloquear(List.of(30L));
    }

    @Test
    void unaSalaPorDiaCompletoCuestaOchoHoras() {
        ReservaDto r = servicio.crear(sala(LocalDate.of(2027, 7, 10), null, null, true, 20, 7L), 7L);

        assertThat(r.diaCompleto()).isTrue();
        assertThat(r.horas()).isEqualTo(8);
        assertThat(r.precioEspacio()).isEqualByComparingTo("560.00");
        assertThat(r.suplementos().getFirst().cantidad()).isEqualTo(8); // asistentes: 25 x 8 horas
        assertThat(r.total()).isEqualByComparingTo("760.00");
    }

    @Test
    void unaSalaNoAdmiteMasAsistentesQueSuAforo() {
        assertThatThrownBy(() -> servicio.crear(sala(LocalDate.of(2027, 7, 10), "09:00", "13:00", false, 41), 7L))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("aforo de 40");
    }

    @Test
    void soloSePuedenElegirLosServiciosQueOfreceLaSala() {
        atlantico.getServicios().remove(asistentes);

        assertThatThrownBy(() -> servicio.crear(sala(LocalDate.of(2027, 7, 10), "09:00", "13:00", false, 20, 7L), 7L))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("no ofrece «Con asistentes»");
    }

    @Test
    void unaSalaOcupadaOBloqueadaDevuelveConflicto() {
        when(ocupacion.ocupados(any(), any())).thenReturn(Set.of(30L));

        assertThatThrownBy(() -> servicio.crear(sala(LocalDate.of(2027, 7, 10), "09:00", "13:00", false, 20), 7L))
                .isInstanceOf(ConflictoException.class).hasMessageContaining("ya no está libre");
    }

    // ───────────── Consulta y cancelacion ─────────────

    @Test
    void unClienteNoVeLaReservaDeOtro() {
        Reserva ajena = reserva(usuario(9L, EstadoUsuario.ACTIVO), Instant.parse("2027-06-29T13:00:00Z"));
        when(reservas.findByLocalizador("IMP-2612-AAAAAA")).thenReturn(Optional.of(ajena));

        assertThatThrownBy(() -> servicio.consultar("imp-2612-aaaaaa", 7L, false))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThat(servicio.consultar("imp-2612-aaaaaa", 7L, true).localizador()).isEqualTo("IMP-2612-AAAAAA");
    }

    @Test
    void cancelarConMasDe48HorasLiberaElEspacioYAnulaElPago() {
        Reserva propia = reserva(lucia, Instant.parse("2027-06-29T13:00:00Z"));
        when(reservas.findByLocalizador("IMP-2612-AAAAAA")).thenReturn(Optional.of(propia));

        ReservaDto r = servicio.cancelar("IMP-2612-AAAAAA", 7L, false);

        assertThat(r.estado()).isEqualTo(EstadoReserva.CANCELADA);
        assertThat(r.canceladaEn()).isNotNull();
        assertThat(r.modificadaEn()).isEqualTo(r.canceladaEn());
        assertThat(r.pago().estado()).isEqualTo(EstadoPago.CANCELADO);
        assertThat(r.sePuedeCancelar()).isFalse();
        ArgumentCaptor<AvisoReserva> aviso = ArgumentCaptor.forClass(AvisoReserva.class);
        verify(eventos).publishEvent(aviso.capture());
        assertThat(aviso.getValue().tipo()).isEqualTo(AvisoReserva.Tipo.CANCELADA);
    }

    @Test
    void conMenosDe48HorasSoloCancelaRecepcion() {
        // Entrada el 9 de diciembre a las 15:00: faltan menos de 48 h
        Reserva propia = reserva(lucia, Instant.parse("2026-12-09T14:00:00Z"));
        when(reservas.findByLocalizador("IMP-2612-AAAAAA")).thenReturn(Optional.of(propia));

        assertThat(servicio.consultar("IMP-2612-AAAAAA", 7L, false).sePuedeCancelar()).isFalse();
        assertThatThrownBy(() -> servicio.cancelar("IMP-2612-AAAAAA", 7L, false))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("llama a recepción");

        assertThat(servicio.cancelar("IMP-2612-AAAAAA", 1L, true).estado()).isEqualTo(EstadoReserva.CANCELADA);
    }

    @Test
    void cancelarDosVecesDevuelveConflicto() {
        Reserva propia = reserva(lucia, Instant.parse("2027-06-29T13:00:00Z"));
        propia.cancelar(RELOJ.instant());
        when(reservas.findByLocalizador("IMP-2612-AAAAAA")).thenReturn(Optional.of(propia));

        assertThatThrownBy(() -> servicio.cancelar("IMP-2612-AAAAAA", 7L, false))
                .isInstanceOf(ConflictoException.class).hasMessageContaining("ya está cancelada");
    }

    // ───────────── Cambio de fechas ─────────────

    @Test
    void cambiarFechasMantieneLaHabitacionYRecalculaElPrecio() {
        Reserva propia = reservaConDesayuno(); // 29/06 a 02/07: 315 + desayuno 24 x 3 = 387
        when(reservas.findByLocalizador("IMP-2612-AAAAAA")).thenReturn(Optional.of(propia));

        // 30/06 (media, 95) + 1/07 y 2/07 (alta, 125) = 345; desayuno 24 x 3 = 72
        ModificacionReserva m = servicio.modificar("IMP-2612-AAAAAA", 7L, false,
                new ModificacionPeticion(LocalDate.of(2027, 6, 30), LocalDate.of(2027, 7, 3), null, null, null, null),
                false);

        assertThat(m.aplicada()).isTrue();
        assertThat(m.totalAnterior()).isEqualByComparingTo("387.00");
        assertThat(m.totalNuevo()).isEqualByComparingTo("417.00");
        assertThat(m.diferencia()).isEqualByComparingTo("30.00");
        assertThat(m.espacio()).isEqualTo("Habitación 101");
        assertThat(m.reserva().inicio()).isEqualTo(OffsetDateTime.parse("2027-06-30T15:00:00+02:00"));
        assertThat(m.reserva().total()).isEqualByComparingTo("417.00");
        assertThat(m.reserva().pago().importe()).isEqualByComparingTo("417.00");
        assertThat(m.reserva().modificadaEn()).isNotNull();
        verify(ocupacion).ocupados(any(), any(), eq(50L)); // la propia reserva no cuenta como ocupacion
        ArgumentCaptor<AvisoReserva> aviso = ArgumentCaptor.forClass(AvisoReserva.class);
        verify(eventos).publishEvent(aviso.capture());
        assertThat(aviso.getValue().tipo()).isEqualTo(AvisoReserva.Tipo.MODIFICADA);
    }

    @Test
    void siSuHabitacionEstaOcupadaSeAsignaOtraDelMismoTipo() {
        when(reservas.findByLocalizador("IMP-2612-AAAAAA")).thenReturn(Optional.of(reservaConDesayuno()));
        when(ocupacion.ocupados(any(), any(), eq(50L))).thenReturn(Set.of(10L));

        ModificacionReserva m = servicio.modificar("IMP-2612-AAAAAA", 7L, false,
                new ModificacionPeticion(LocalDate.of(2027, 6, 30), LocalDate.of(2027, 7, 3), null, null, null, null),
                false);

        assertThat(m.espacio()).isEqualTo("Habitación 102");
    }

    @Test
    void simularSoloCalculaLaDiferenciaSinGuardar() {
        Reserva propia = reservaConDesayuno();
        when(reservas.findByLocalizador("IMP-2612-AAAAAA")).thenReturn(Optional.of(propia));

        ModificacionReserva m = servicio.modificar("IMP-2612-AAAAAA", 7L, false,
                new ModificacionPeticion(LocalDate.of(2027, 6, 30), LocalDate.of(2027, 7, 3), null, null, null, null),
                true);

        assertThat(m.aplicada()).isFalse();
        assertThat(m.reserva()).isNull();
        assertThat(m.diferencia()).isEqualByComparingTo("30.00");
        assertThat(propia.getTotal()).isEqualByComparingTo("387.00");
        assertThat(propia.getModificadaEn()).isNull();
        verify(reservas, never()).saveAndFlush(any());
        verify(eventos, never()).publishEvent(any());
    }

    // ───────────── Pago al cambiar las fechas (#77) ─────────────

    @Test
    void siSubeElPrecioDeUnaReservaPagadaQuedaPendienteSoloLaDiferencia() {
        Reserva propia = reservaConDesayuno();
        cobrar(propia, "387.00");

        ModificacionReserva m = alza(false);

        assertThat(m.aDevolver()).isEqualByComparingTo("0");
        assertThat(m.pendiente()).isEqualByComparingTo("30.00");
        comprobarPago(m.reserva(), EstadoPago.PENDIENTE, "30.00", "387.00", "30.00", "0");
        assertThat(m.reserva().pago().metodo()).isEqualTo(MetodoPago.EN_HOTEL);
        assertThat(datosDelAviso().pendiente()).isEqualByComparingTo("30.00");
    }

    @Test
    void conUnPagoParcialElPendienteEsLoQueFaltaDelTotalNuevo() {
        Reserva propia = reservaConDesayuno();
        cobrar(propia, "100.00");

        comprobarPago(alza(false).reserva(), EstadoPago.PENDIENTE, "317.00", "100.00", "317.00", "0");
        assertThat(propia.getPagos()).hasSize(2);
    }

    @Test
    void siBajaElPrecioDeUnaReservaPagadaSeDevuelveLaDiferenciaYAlCancelarElResto() {
        Reserva propia = reservaConDesayuno();
        cobrar(propia, "387.00");

        ModificacionReserva m = baja(false);
        BigDecimal devuelto = new BigDecimal("387.00").subtract(m.totalNuevo());

        assertThat(devuelto).isPositive();
        assertThat(m.aDevolver()).isEqualByComparingTo(devuelto);
        assertThat(m.pendiente()).isEqualByComparingTo("0");
        assertThat(m.reserva().pago().estado()).isEqualTo(EstadoPago.PAGADO);
        assertThat(m.reserva().pago().pagado()).isEqualByComparingTo(m.totalNuevo());
        assertThat(m.reserva().pago().devuelto()).isEqualByComparingTo(devuelto);
        assertThat(propia.getPagos().getFirst().getDevoluciones()).singleElement()
                .satisfies(d -> assertThat(d.getFecha()).isEqualTo(RELOJ.instant()));
        assertThat(datosDelAviso().devolucion()).isEqualByComparingTo(devuelto);

        clearInvocations(eventos);
        ReservaDto cancelada = servicio.cancelar("IMP-2612-AAAAAA", 7L, false);

        assertThat(datosDelAviso().devolucion()).isEqualByComparingTo(m.totalNuevo());
        comprobarPago(cancelada, EstadoPago.REEMBOLSADO, "387.00", "0", "0", "387.00");
    }

    @Test
    void siLoCobradoPasaDelTotalNuevoSeAnulaElPendienteYSeDevuelveDesdeElUltimoCobro() {
        Reserva propia = reservaConDesayuno();
        cobrar(propia, "100.00");
        cobrar(propia, "20.00");
        cobrar(propia, "200.00"); // cobrados 320, pendientes 67

        ModificacionReserva m = baja(false);

        BigDecimal sobra = new BigDecimal("320.00").subtract(m.totalNuevo());
        assertThat(m.aDevolver()).isEqualByComparingTo(sobra);
        assertThat(propia.getPagos()).extracting(Pago::getEstado).containsExactly(EstadoPago.CANCELADO,
                EstadoPago.PAGADO, EstadoPago.PAGADO, EstadoPago.PAGADO);
        assertThat(propia.getPagos().get(3).importeDevuelto()).isEqualByComparingTo(sobra);
        assertThat(m.reserva().pago().estado()).isEqualTo(EstadoPago.PAGADO);
        assertThat(m.reserva().pago().pagado()).isEqualByComparingTo(m.totalNuevo());
    }

    @Test
    void unaDevolucionMayorQueElUltimoCobroSeReparteEntreVarios() {
        Reserva r = reservaConDesayuno();
        r.registrarCobroEnHotel(new BigDecimal("300.00"), RELOJ.instant());
        r.registrarCobroEnHotel(new BigDecimal("87.00"), RELOJ.instant().plusSeconds(60));

        r.cambiarPeriodo(h101.getEspacio(), r.getInicio(), r.getFin(), new BigDecimal("200.00"), s -> 0, RELOJ.instant());

        assertThat(r.getPagos()).extracting(p -> p.importeDevuelto().intValue()).containsExactly(87, 100);
        assertThat(r.importePagado()).isEqualByComparingTo("200.00");
        assertThat(r.importePendiente()).isEqualByComparingTo("0");
    }

    @Test
    void trasDevolverSiElPrecioVuelveASubirSeCuentaSoloLoQueQuedaCobrado() {
        Reserva propia = reservaConDesayuno();
        cobrar(propia, "387.00");
        BigDecimal cobrado = baja(false).totalNuevo();

        ModificacionReserva m = alza(false);

        assertThat(m.pendiente()).isEqualByComparingTo(new BigDecimal("417.00").subtract(cobrado));
        assertThat(m.reserva().pago().importe()).isEqualByComparingTo(m.pendiente());
    }

    @Test
    void sinPagarNoHayDevolucionYAlSimularNoSeTocanLosPagos() {
        Reserva propia = reservaConDesayuno();
        when(reservas.findByLocalizador("IMP-2612-AAAAAA")).thenReturn(Optional.of(propia));

        ModificacionReserva sinPagar = baja(true);
        assertThat(sinPagar.diferencia()).isNegative();
        assertThat(sinPagar.aDevolver()).isEqualByComparingTo("0");
        assertThat(sinPagar.pendiente()).isEqualByComparingTo(sinPagar.totalNuevo());

        cobrar(propia, "387.00");
        ModificacionReserva pagada = baja(true);
        assertThat(pagada.aDevolver()).isEqualByComparingTo(pagada.diferencia().negate());
        assertThat(propia.importeDevuelto()).isEqualByComparingTo("0");
        assertThat(propia.importePagado()).isEqualByComparingTo("387.00");
    }

    private void cobrar(Reserva r, String importe) {
        r.registrarCobroEnHotel(new BigDecimal(importe), RELOJ.instant());
        when(reservas.findByLocalizador("IMP-2612-AAAAAA")).thenReturn(Optional.of(r));
    }

    /** Del 30/06 al 3/07: 417 EUR en vez de 387. */
    private ModificacionReserva alza(boolean simular) {
        return cambiar(LocalDate.of(2027, 6, 30), LocalDate.of(2027, 7, 3), simular);
    }

    /** Dos noches en vez de tres. */
    private ModificacionReserva baja(boolean simular) {
        return cambiar(LocalDate.of(2027, 6, 29), LocalDate.of(2027, 7, 1), simular);
    }

    private ModificacionReserva cambiar(LocalDate entrada, LocalDate salida, boolean simular) {
        return servicio.modificar("IMP-2612-AAAAAA", 7L, false,
                new ModificacionPeticion(entrada, salida, null, null, null, null), simular);
    }

    private DatosReserva datosDelAviso() {
        ArgumentCaptor<AvisoReserva> aviso = ArgumentCaptor.forClass(AvisoReserva.class);
        verify(eventos).publishEvent(aviso.capture());
        return aviso.getValue().datos();
    }

    private static void comprobarPago(ReservaDto r, EstadoPago estado, String importe, String pagado, String pendiente,
            String devuelto) {
        assertThat(r.pago().estado()).isEqualTo(estado);
        assertThat(r.pago().importe()).isEqualByComparingTo(importe);
        assertThat(r.pago().pagado()).isEqualByComparingTo(pagado);
        assertThat(r.pago().pendiente()).isEqualByComparingTo(pendiente);
        assertThat(r.pago().devuelto()).isEqualByComparingTo(devuelto);
    }

    @Test
    void noSeCambiaConMenosDe48HorasNiALasMismasFechas() {
        Reserva cercana = reserva(lucia, Instant.parse("2026-12-09T14:00:00Z"));
        when(reservas.findByLocalizador("IMP-2612-AAAAAA")).thenReturn(Optional.of(cercana));
        assertThatThrownBy(() -> servicio.modificar("IMP-2612-AAAAAA", 7L, false,
                new ModificacionPeticion(LocalDate.of(2027, 6, 30), LocalDate.of(2027, 7, 3), null, null, null, null),
                false)).isInstanceOf(ReglaNegocioException.class).hasMessageContaining("llama a recepción");

        when(reservas.findByLocalizador("IMP-2612-BBBBBB")).thenReturn(Optional.of(reservaConDesayuno()));
        assertThatThrownBy(() -> servicio.modificar("IMP-2612-BBBBBB", 7L, false,
                new ModificacionPeticion(LocalDate.of(2027, 6, 29), LocalDate.of(2027, 7, 2), null, null, null, null),
                false)).isInstanceOf(ReglaNegocioException.class).hasMessageContaining("las mismas");
    }

    @Test
    void cancelarGuardaElMotivo() {
        when(reservas.findByLocalizador("IMP-2612-AAAAAA")).thenReturn(Optional.of(reservaConDesayuno()));

        ReservaDto r = servicio.cancelar("IMP-2612-AAAAAA", 7L, false, "  Cambio de planes ");

        assertThat(r.motivoCancelacion()).isEqualTo("Cambio de planes");
    }

    // ───────────── Datos de prueba ─────────────

    private static ReservaPeticion habitacion(LocalDate entrada, LocalDate salida, int personas, Long... suplementos) {
        return new ReservaPeticion(2L, null, entrada, salida, null, null, null, null, personas, List.of(suplementos), null);
    }

    private static ReservaPeticion sala(LocalDate fecha, String inicio, String fin, boolean diaCompleto, int personas,
            Long... suplementos) {
        return new ReservaPeticion(null, 30L, null, null, fecha, inicio == null ? null : LocalTime.parse(inicio),
                fin == null ? null : LocalTime.parse(fin), diaCompleto, personas, List.of(suplementos), null);
    }

    private Reserva reserva(Usuario cliente, Instant inicio) {
        Reserva r = new Reserva("IMP-2612-AAAAAA", cliente, cliente, h101.getEspacio(), OrigenReserva.WEB, inicio,
                inicio.plusSeconds(3 * 86400 - 3 * 3600), 2, new BigDecimal("315.00"), RELOJ.instant());
        r.anadirPago(MetodoPago.EN_HOTEL, RELOJ.instant());
        return r;
    }

    /** Reserva de la 101 del 29/06 (15:00) al 02/07 (12:00) de 2027, con desayuno; id 50. */
    private Reserva reservaConDesayuno() {
        Reserva r = new Reserva("IMP-2612-AAAAAA", lucia, lucia, h101.getEspacio(), OrigenReserva.WEB,
                Instant.parse("2027-06-29T13:00:00Z"), Instant.parse("2027-07-02T10:00:00Z"), 2,
                new BigDecimal("315.00"), RELOJ.instant());
        r.anadirSuplemento(desayuno, 3);
        r.anadirPago(MetodoPago.EN_HOTEL, RELOJ.instant());
        ReflectionTestUtils.setField(r, "id", 50L);
        return r;
    }

    private static Usuario usuario(Long id, EstadoUsuario estado) {
        Usuario u = mock(Usuario.class);
        when(u.getId()).thenReturn(id);
        when(u.getEstado()).thenReturn(estado);
        when(u.getEmail()).thenReturn("cliente" + id + "@example.com");
        when(u.getNombre()).thenReturn("Cliente " + id);
        return u;
    }

    private Habitacion habitacion(Long id, int numero, int plazas) {
        Habitacion h = new Habitacion(conId(new Espacio(TipoEspacio.HABITACION, true), id));
        ReflectionTestUtils.setField(h, "id", id);
        h.setNumero(numero);
        h.setPlanta(1);
        h.setTipo(doble);
        h.setPlazas(plazas);
        return h;
    }

    private Sala sala(Long id, String nombre, int aforo) {
        Sala s = new Sala(conId(new Espacio(TipoEspacio.SALA, true), id));
        ReflectionTestUtils.setField(s, "id", id);
        s.setNombre(nombre);
        s.setAforo(aforo);
        s.getServicios().addAll(List.of(catering, asistentes));
        return s;
    }

    private static Suplemento suplemento(Long id, TipoEspacio ambito, String nombre, String precio,
            UnidadSuplemento unidad) {
        return conId(new Suplemento(ambito, nombre, new BigDecimal(precio), unidad), id);
    }

    private static <T> T conId(T entidad, Long id) {
        ReflectionTestUtils.setField(entidad, "id", id);
        return entidad;
    }
}
