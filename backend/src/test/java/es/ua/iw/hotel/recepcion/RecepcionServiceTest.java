package es.ua.iw.hotel.recepcion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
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

import es.ua.iw.hotel.comun.OcupacionEspacios;
import es.ua.iw.hotel.comun.RecursoNoEncontradoException;
import es.ua.iw.hotel.comun.ReglaNegocioException;
import es.ua.iw.hotel.correo.ServicioCorreo;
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
import es.ua.iw.hotel.modelo.TipoEspacio;
import es.ua.iw.hotel.modelo.TipoToken;
import es.ua.iw.hotel.modelo.Usuario;
import es.ua.iw.hotel.recepcion.dto.BloqueoDto;
import es.ua.iw.hotel.recepcion.dto.BloqueoPeticion;
import es.ua.iw.hotel.recepcion.dto.DatosClienteRecepcion;
import es.ua.iw.hotel.recepcion.dto.ReservaRecepcionDto;
import es.ua.iw.hotel.recepcion.dto.ReservaRecepcionPeticion;
import es.ua.iw.hotel.repositorio.BloqueoRepository;
import es.ua.iw.hotel.repositorio.EspacioRepository;
import es.ua.iw.hotel.repositorio.HabitacionRepository;
import es.ua.iw.hotel.repositorio.ReservaRepository;
import es.ua.iw.hotel.repositorio.SalaRepository;
import es.ua.iw.hotel.repositorio.UsuarioRepository;
import es.ua.iw.hotel.reservas.ReservaService;
import es.ua.iw.hotel.reservas.dto.ReservaDto;
import es.ua.iw.hotel.seguridad.EnlacesAcceso;

/** Reservas presenciales/telefonicas y bloqueos de espacios desde recepcion (CU-06 a CU-10). */
class RecepcionServiceTest {

    private final Clock reloj = Clock.fixed(Instant.parse("2026-12-10T10:00:00Z"), ZoneId.of("Europe/Madrid"));
    private final ReservaService reservaService = mock(ReservaService.class);
    private final ReservaRepository reservas = mock(ReservaRepository.class);
    private final BloqueoRepository bloqueos = mock(BloqueoRepository.class);
    private final EspacioRepository espacios = mock(EspacioRepository.class);
    private final HabitacionRepository habitaciones = mock(HabitacionRepository.class);
    private final SalaRepository salas = mock(SalaRepository.class);
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final OcupacionEspacios ocupacion = mock(OcupacionEspacios.class);
    private final EnlacesAcceso enlaces = mock(EnlacesAcceso.class);
    private final ServicioCorreo correo = mock(ServicioCorreo.class);

    private final RecepcionService servicio = new RecepcionService(reservaService, reservas, bloqueos, espacios,
            habitaciones, salas, usuarios, ocupacion, enlaces, correo, reloj);

    @Test
    void reservaParaClienteNuevoCreaCuentaPendienteYEnviaEnlaceDeActivacion() {
        Usuario recep = usuario(2L, "María", "Gil", "maria@hotel.example", "+34 600 000 001", Rol.RECEPCION,
                EstadoUsuario.ACTIVO);
        when(usuarios.findById(2L)).thenReturn(Optional.of(recep));
        when(usuarios.findByEmailIgnoreCase("nuevo@example.com")).thenReturn(Optional.empty());
        when(usuarios.findFirstByTelefono("+34 611 222 333")).thenReturn(Optional.empty());
        when(usuarios.save(any(Usuario.class))).thenAnswer(inv -> {
            Usuario u = inv.getArgument(0);
            ReflectionTestUtils.setField(u, "id", 15L);
            return u;
        });
        when(enlaces.crear(15L, TipoToken.ACTIVACION)).thenReturn("tok-act");
        when(reservaService.crearDesdeRecepcion(any(), eq(null), any(Usuario.class), eq(recep), eq(true)))
                .thenReturn(reservaDto());

        ReservaRecepcionDto resultado = servicio.crearReserva(peticion("nuevo@example.com", "+34 611 222 333", true),
                2L);

        assertThat(resultado.clienteNuevo()).isTrue();
        assertThat(resultado.cliente().estado()).isEqualTo(EstadoUsuario.PENDIENTE_ACTIVACION);
        assertThat(resultado.creadaPor().email()).isEqualTo("maria@hotel.example");
        verify(enlaces).crear(15L, TipoToken.ACTIVACION);
        verify(correo).enviarActivacion("nuevo@example.com", "Ana", "tok-act");
        verify(reservaService).crearDesdeRecepcion(any(), eq(null), any(Usuario.class), eq(recep), eq(true));
    }

    @Test
    void reservaParaClienteExistenteReutilizaCuentaYPermiteDesmarcarCorreo() {
        Usuario recep = usuario(2L, "María", "Gil", "maria@hotel.example", null, Rol.RECEPCION, EstadoUsuario.ACTIVO);
        Usuario existente = usuario(7L, "Lucía", "Martínez", "lucia@example.com", "+34 622 333 444", Rol.CLIENTE,
                EstadoUsuario.ACTIVO);
        when(usuarios.findById(2L)).thenReturn(Optional.of(recep));
        when(usuarios.findByEmailIgnoreCase("otro@example.com")).thenReturn(Optional.empty());
        when(usuarios.findFirstByTelefono("+34 622 333 444")).thenReturn(Optional.of(existente));
        when(reservaService.crearDesdeRecepcion(any(), eq(null), eq(existente), eq(recep), eq(false)))
                .thenReturn(reservaDto());

        ReservaRecepcionDto resultado = servicio.crearReserva(peticion("otro@example.com", "+34 622 333 444", false),
                2L);

        assertThat(resultado.clienteNuevo()).isFalse();
        assertThat(resultado.cliente().id()).isEqualTo(7L);
        verify(usuarios, never()).save(any());
        verifyNoInteractions(enlaces, correo);
        verify(reservaService).crearDesdeRecepcion(any(), eq(null), eq(existente), eq(recep), eq(false));
    }

    @Test
    void crearBloqueoRechaza409ListandoReservasActivasSolapadas() {
        Usuario recep = usuario(2L, "María", "Gil", "maria@hotel.example", null, Rol.RECEPCION, EstadoUsuario.ACTIVO);
        Espacio espacio = espacio(10L, TipoEspacio.HABITACION);
        Usuario cliente = usuario(7L, "Lucía", "Martínez", "lucia@example.com", null, Rol.CLIENTE,
                EstadoUsuario.ACTIVO);
        Reserva solapada = new Reserva("IMP-2612-AAA111", cliente, cliente, espacio, OrigenReserva.WEB,
                Instant.parse("2027-07-10T13:00:00Z"), Instant.parse("2027-07-12T10:00:00Z"), 2,
                new BigDecimal("240.00"), reloj.instant());

        when(usuarios.findById(2L)).thenReturn(Optional.of(recep));
        when(espacios.findById(10L)).thenReturn(Optional.of(espacio));
        when(reservas.findActivasSolapadas(eq(10L), any(), any(), eq(reloj.instant()))).thenReturn(List.of(solapada));

        BloqueoPeticion p = new BloqueoPeticion(10L, OffsetDateTime.parse("2027-07-10T15:00:00+02:00"),
                OffsetDateTime.parse("2027-07-11T12:00:00+02:00"), "Pintura");

        assertThatThrownBy(() -> servicio.crearBloqueo(p, 2L))
                .isInstanceOf(BloqueoConflictoException.class)
                .satisfies(ex -> {
                    BloqueoConflictoException c = (BloqueoConflictoException) ex;
                    assertThat(c.getReservasAfectadas()).hasSize(1);
                    assertThat(c.getReservasAfectadas().getFirst().localizador()).isEqualTo("IMP-2612-AAA111");
                });
        verify(bloqueos, never()).saveAndFlush(any());
    }

    @Test
    void crearYDesbloquearEspacioLibreFunciona() {
        Usuario recep = usuario(2L, "María", "Gil", "maria@hotel.example", null, Rol.RECEPCION, EstadoUsuario.ACTIVO);
        Espacio espacio = espacio(10L, TipoEspacio.HABITACION);
        Habitacion hab = BeanUtils.instantiateClass(Habitacion.class);
        ReflectionTestUtils.setField(hab, "id", 10L);
        ReflectionTestUtils.setField(hab, "numero", 204);

        when(usuarios.findById(2L)).thenReturn(Optional.of(recep));
        when(espacios.findById(10L)).thenReturn(Optional.of(espacio));
        when(habitaciones.findById(10L)).thenReturn(Optional.of(hab));
        when(reservas.findActivasSolapadas(eq(10L), any(), any(), eq(reloj.instant()))).thenReturn(List.of());
        when(bloqueos.findActivosSolapados(eq(10L), any(), any())).thenReturn(List.of());
        when(bloqueos.saveAndFlush(any(Bloqueo.class))).thenAnswer(inv -> {
            Bloqueo b = inv.getArgument(0);
            ReflectionTestUtils.setField(b, "id", 99L);
            return b;
        });

        BloqueoPeticion p = new BloqueoPeticion(10L, OffsetDateTime.parse("2027-07-10T15:00:00+02:00"),
                OffsetDateTime.parse("2027-07-12T12:00:00+02:00"), "Mantenimiento");
        BloqueoDto dto = servicio.crearBloqueo(p, 2L);

        assertThat(dto.id()).isEqualTo(99L);
        assertThat(dto.nombreEspacio()).isEqualTo("Habitación 204");
        assertThat(dto.creadoPorNombre()).isEqualTo("María Gil");
        verify(ocupacion).bloquear(List.of(10L));

        Bloqueo activo = new Bloqueo(espacio, p.desde().toInstant(), p.hasta().toInstant(), "Mantenimiento", recep,
                reloj.instant());
        when(bloqueos.findByIdAndLiberadoEnIsNull(99L)).thenReturn(Optional.of(activo));
        servicio.desbloquear(99L);
        assertThat(activo.getLiberadoEn()).isEqualTo(reloj.instant());

        when(bloqueos.findByIdAndLiberadoEnIsNull(100L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> servicio.desbloquear(100L)).isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void bloquearConFechasInvalidasOPasadasLanza422() {
        BloqueoPeticion invertidas = new BloqueoPeticion(10L, OffsetDateTime.parse("2027-07-12T12:00:00+02:00"),
                OffsetDateTime.parse("2027-07-10T15:00:00+02:00"), "Error");
        BloqueoPeticion pasadas = new BloqueoPeticion(10L, OffsetDateTime.parse("2026-12-01T15:00:00+01:00"),
                OffsetDateTime.parse("2026-12-02T12:00:00+01:00"), "Pasado");

        assertThatThrownBy(() -> servicio.crearBloqueo(invertidas, 2L)).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> servicio.crearBloqueo(pasadas, 2L)).isInstanceOf(ReglaNegocioException.class);
    }

    private static ReservaRecepcionPeticion peticion(String email, String telefono, boolean enviarCorreo) {
        return new ReservaRecepcionPeticion(2L, null, null, LocalDate.of(2027, 6, 28), LocalDate.of(2027, 7, 2), null,
                null, null, null, 2, List.of(),
                new DatosClienteRecepcion("Ana", "Pérez", email, telefono, null, null, null, null, null), enviarCorreo);
    }

    private static ReservaDto reservaDto() {
        OffsetDateTime ahora = OffsetDateTime.parse("2026-12-10T11:00:00+01:00");
        return new ReservaDto("IMP-2612-7KQ4ZP", EstadoReserva.CONFIRMADA, OrigenReserva.RECEPCION,
                new ReservaDto.EspacioReservado(TipoEspacio.HABITACION, 10L, "Habitación 204", 2L, "Doble superior"),
                OffsetDateTime.parse("2027-06-28T15:00:00+02:00"), OffsetDateTime.parse("2027-07-02T12:00:00+02:00"),
                4, null, null, 2, new BigDecimal("480.00"), List.of(), new BigDecimal("480.00"),
                new ReservaDto.PagoReserva(MetodoPago.EN_HOTEL, EstadoPago.PENDIENTE, new BigDecimal("480.00"),
                        new BigDecimal("0.00"), new BigDecimal("480.00"), new BigDecimal("0.00"),
                    new BigDecimal("0.00"), null),
                OffsetDateTime.parse("2027-06-26T15:00:00+02:00"), true, ahora, null, null, null);
    }

    private static Usuario usuario(Long id, String nombre, String apellidos, String email, String telefono, Rol rol,
            EstadoUsuario estado) {
        Usuario u = BeanUtils.instantiateClass(Usuario.class);
        ReflectionTestUtils.setField(u, "id", id);
        ReflectionTestUtils.setField(u, "nombre", nombre);
        ReflectionTestUtils.setField(u, "apellidos", apellidos);
        ReflectionTestUtils.setField(u, "email", email);
        ReflectionTestUtils.setField(u, "telefono", telefono);
        ReflectionTestUtils.setField(u, "rol", rol);
        ReflectionTestUtils.setField(u, "estado", estado);
        return u;
    }

    private static Espacio espacio(Long id, TipoEspacio tipo) {
        Espacio e = BeanUtils.instantiateClass(Espacio.class);
        ReflectionTestUtils.setField(e, "id", id);
        ReflectionTestUtils.setField(e, "tipo", tipo);
        ReflectionTestUtils.setField(e, "activo", true);
        return e;
    }
}
