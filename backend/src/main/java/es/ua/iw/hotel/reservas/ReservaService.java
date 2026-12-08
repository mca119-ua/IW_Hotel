package es.ua.iw.hotel.reservas;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.ua.iw.hotel.catalogo.DatosEspacios;
import es.ua.iw.hotel.comun.ConflictoException;
import es.ua.iw.hotel.comun.OcupacionEspacios;
import es.ua.iw.hotel.comun.RecursoNoEncontradoException;
import es.ua.iw.hotel.comun.ReglaNegocioException;
import es.ua.iw.hotel.correo.ServicioCorreo.DatosReserva;
import es.ua.iw.hotel.disponibilidad.CalculadoraPrecios;
import es.ua.iw.hotel.disponibilidad.PeriodoReserva;
import es.ua.iw.hotel.disponibilidad.dto.PrecioDia;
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
import es.ua.iw.hotel.modelo.TipoEspacio;
import es.ua.iw.hotel.modelo.TipoHabitacion;
import es.ua.iw.hotel.modelo.Usuario;
import es.ua.iw.hotel.reservas.dto.ReservaDto;
import es.ua.iw.hotel.reservas.dto.ReservaPeticion;
import es.ua.iw.hotel.repositorio.HabitacionRepository;
import es.ua.iw.hotel.repositorio.ReservaRepository;
import es.ua.iw.hotel.repositorio.SalaRepository;
import es.ua.iw.hotel.repositorio.SuplementoRepository;
import es.ua.iw.hotel.repositorio.TemporadaPeriodoRepository;
import es.ua.iw.hotel.repositorio.TipoHabitacionRepository;
import es.ua.iw.hotel.repositorio.UsuarioRepository;

/**
 * Reservas web con pago en el hotel (CU-05). Al crear una reserva se vuelve a comprobar, dentro de la
 * misma transaccion y con el espacio bloqueado, que esta libre (RF-01, RF-02, RF-15); el precio se
 * calcula con las tarifas vigentes y queda congelado en la reserva (RF-16, RF-17, RF-27).
 */
@Service
@Transactional
public class ReservaService {

    /** El cliente puede cancelar por la web hasta 48 h antes de la entrada (CU-15). */
    public static final Duration PLAZO_CANCELACION = Duration.ofHours(48);

    private static final String LETRAS_LOCALIZADOR = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // sin O/0 ni I/1
    private static final DateTimeFormatter MES_LOCALIZADOR = DateTimeFormatter.ofPattern("yyMM");
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DIA_Y_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy 'a las' HH:mm");

    private final ReservaRepository reservas;
    private final UsuarioRepository usuarios;
    private final TipoHabitacionRepository tipos;
    private final HabitacionRepository habitaciones;
    private final SalaRepository salas;
    private final SuplementoRepository suplementos;
    private final TemporadaPeriodoRepository periodos;
    private final DatosEspacios datos;
    private final OcupacionEspacios ocupacion;
    private final ApplicationEventPublisher eventos;
    private final Clock reloj;
    private final SecureRandom aleatorio = new SecureRandom();

    public ReservaService(ReservaRepository reservas, UsuarioRepository usuarios, TipoHabitacionRepository tipos,
            HabitacionRepository habitaciones, SalaRepository salas, SuplementoRepository suplementos,
            TemporadaPeriodoRepository periodos, DatosEspacios datos, OcupacionEspacios ocupacion,
            ApplicationEventPublisher eventos, Clock reloj) {
        this.reservas = reservas;
        this.usuarios = usuarios;
        this.tipos = tipos;
        this.habitaciones = habitaciones;
        this.salas = salas;
        this.suplementos = suplementos;
        this.periodos = periodos;
        this.datos = datos;
        this.ocupacion = ocupacion;
        this.eventos = eventos;
        this.reloj = reloj;
    }

    /** Reserva web del usuario de la sesion, que debe tener la cuenta activada (RF-03, RF-40). */
    public ReservaDto crear(ReservaPeticion p, Long usuarioId) {
        Usuario cliente = usuarios.findById(usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", usuarioId));
        if (cliente.getEstado() != EstadoUsuario.ACTIVO) {
            throw new ReglaNegocioException("Tu cuenta aún no está activada: abre el enlace que te enviamos por "
                    + "correo y elige tu contraseña para poder reservar.");
        }
        Instant ahora = reloj.instant();
        List<Suplemento> elegidos = cargarSuplementos(p.suplementosElegidos());

        Reserva reserva = p.esHabitacion()
                ? reservarHabitacion(p, cliente, elegidos, ahora)
                : reservarSala(p, cliente, elegidos, ahora);
        reserva.anadirPago(MetodoPago.EN_HOTEL, ahora);
        try {
            reservas.saveAndFlush(reserva);
        } catch (DataIntegrityViolationException e) {
            // Ultima defensa: la restriccion de la BD que impide solapes (no deberia llegar aqui con el bloqueo)
            throw new ConflictoException("El espacio ya no está libre en esas fechas. Vuelve a buscar disponibilidad.");
        }

        Descripcion d = describir(reserva);
        eventos.publishEvent(new AvisoReserva(AvisoReserva.Tipo.CONFIRMADA, cliente.getEmail(), cliente.getNombre(),
                datosCorreo(reserva, d)));
        return aDto(reserva, d, false);
    }

    /** Una reserva por su localizador: la del propio cliente o, para el personal, cualquiera. */
    @Transactional(readOnly = true)
    public ReservaDto consultar(String localizador, Long usuarioId, boolean personal) {
        Reserva reserva = buscar(localizador, usuarioId, personal);
        return aDto(reserva, describir(reserva), personal);
    }

    /**
     * Cancela una reserva y libera el espacio. El cliente solo puede hacerlo hasta 48 h antes de la entrada;
     * el personal, siempre (CU-15). Lo pagado se devuelve y lo pendiente ya no se cobra (RF-25).
     */
    public ReservaDto cancelar(String localizador, Long usuarioId, boolean personal) {
        Reserva reserva = buscar(localizador, usuarioId, personal);
        if (reserva.getEstado() == EstadoReserva.CANCELADA) {
            throw new ConflictoException("La reserva " + reserva.getLocalizador() + " ya está cancelada.");
        }
        Instant ahora = reloj.instant();
        if (!personal && !ahora.isBefore(limiteCancelacion(reserva))) {
            throw new ReglaNegocioException("Quedan menos de 48 horas para la entrada: para cancelar o cambiar la "
                    + "reserva, llama a recepción.");
        }
        reserva.cancelar(ahora);
        reserva.getPagos().forEach(Pago::anularPorCancelacion);

        Descripcion d = describir(reserva);
        Usuario cliente = reserva.getCliente();
        eventos.publishEvent(new AvisoReserva(AvisoReserva.Tipo.CANCELADA, cliente.getEmail(), cliente.getNombre(),
                datosCorreo(reserva, d)));
        return aDto(reserva, d, personal);
    }

    // ───────────── Habitaciones ─────────────

    private Reserva reservarHabitacion(ReservaPeticion p, Usuario cliente, List<Suplemento> elegidos, Instant ahora) {
        TipoHabitacion tipo = tipos.findById(p.tipoHabitacionId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Tipo de habitación", p.tipoHabitacionId()));
        PeriodoReserva periodo = PeriodoReserva.estancia(p.entrada(), p.salida(), reloj);
        validarSuplementos(elegidos, TipoEspacio.HABITACION, null);

        List<Habitacion> delTipo = habitaciones.findAllByOrderByNumeroAsc().stream()
                .filter(Habitacion::isActiva)
                .filter(h -> h.getTipo().getId().equals(tipo.getId()))
                .toList();
        if (delTipo.isEmpty()) {
            throw new RecursoNoEncontradoException("Tipo de habitación", p.tipoHabitacionId());
        }
        List<Habitacion> conPlazas = delTipo.stream().filter(h -> h.getPlazas() >= p.personas()).toList();
        if (conPlazas.isEmpty()) {
            throw new ReglaNegocioException("Las habitaciones «" + tipo.getNombre() + "» admiten como máximo "
                    + delTipo.stream().mapToInt(Habitacion::getPlazas).max().orElse(0) + " huéspedes.");
        }

        // Precio de cada noche segun su temporada (RF-16)
        Map<NivelTemporada, BigDecimal> tarifas = datos.preciosDeTipos(List.of(tipo.getId()))
                .getOrDefault(tipo.getId(), Map.of());
        List<PrecioDia> noches = CalculadoraPrecios.noches(p.entrada(), p.salida(),
                periodos.findSolapados(p.entrada(), p.salida().minusDays(1)), tarifas);
        if (noches == null) {
            throw new ReglaNegocioException("El tipo «" + tipo.getNombre() + "» no tiene tarifa para todas las "
                    + "temporadas de esas fechas.");
        }

        // Comprobacion definitiva con las habitaciones bloqueadas hasta el final de la transaccion
        ocupacion.bloquear(conPlazas.stream().map(Habitacion::getId).toList());
        Set<Long> ocupadas = ocupacion.ocupados(periodo.inicio(), periodo.fin());
        Habitacion asignada = conPlazas.stream()
                .filter(h -> !ocupadas.contains(h.getId()))
                .min(Comparator.comparingInt(Habitacion::getPlazas).thenComparingInt(Habitacion::getNumero))
                .orElseThrow(() -> new ConflictoException("Ya no quedan habitaciones «" + tipo.getNombre()
                        + "» libres en esas fechas. Vuelve a buscar disponibilidad."));

        Reserva reserva = new Reserva(nuevoLocalizador(ahora), cliente, cliente, asignada.getEspacio(),
                OrigenReserva.WEB, periodo.inicio().toInstant(), periodo.fin().toInstant(), p.personas(),
                CalculadoraPrecios.total(noches), ahora);
        elegidos.forEach(s -> reserva.anadirSuplemento(s, cantidad(s, periodo, p.personas())));
        return reserva;
    }

    // ───────────── Salas ─────────────

    private Reserva reservarSala(ReservaPeticion p, Usuario cliente, List<Suplemento> elegidos, Instant ahora) {
        Sala sala = salas.findById(p.salaId()).filter(Sala::isActiva)
                .orElseThrow(() -> new RecursoNoEncontradoException("Sala", p.salaId()));
        PeriodoReserva periodo = PeriodoReserva.sala(p.fecha(), p.horaInicio(), p.horaFin(), p.esDiaCompleto(), reloj);
        if (p.personas() > sala.getAforo()) {
            throw new ReglaNegocioException("La sala «" + sala.getNombre() + "» tiene un aforo de " + sala.getAforo()
                    + " personas."); // RF-20
        }
        validarSuplementos(elegidos, TipoEspacio.SALA, sala);

        NivelTemporada nivel = CalculadoraPrecios.nivelDe(p.fecha(), periodos.findSolapados(p.fecha(), p.fecha()));
        BigDecimal precioHora = datos.preciosDeSalas(List.of(sala.getId())).getOrDefault(sala.getId(), Map.of())
                .get(nivel);
        if (precioHora == null) {
            throw new ReglaNegocioException("La sala «" + sala.getNombre() + "» no tiene tarifa para esa temporada.");
        }

        ocupacion.bloquear(List.of(sala.getId()));
        if (ocupacion.ocupados(periodo.inicio(), periodo.fin()).contains(sala.getId())) {
            throw new ConflictoException("La sala «" + sala.getNombre() + "» ya no está libre en esa franja. "
                    + "Vuelve a buscar disponibilidad.");
        }

        Reserva reserva = new Reserva(nuevoLocalizador(ahora), cliente, cliente, sala.getEspacio(), OrigenReserva.WEB,
                periodo.inicio().toInstant(), periodo.fin().toInstant(), p.personas(),
                CalculadoraPrecios.precioSala(precioHora, periodo.horas()), ahora);
        elegidos.forEach(s -> reserva.anadirSuplemento(s, cantidad(s, periodo, p.personas())));
        return reserva;
    }

    // ───────────── Suplementos ─────────────

    private List<Suplemento> cargarSuplementos(List<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<Long, Suplemento> porId = suplementos.findAllById(ids).stream()
                .collect(Collectors.toMap(Suplemento::getId, Function.identity()));
        return ids.stream()
                .map(id -> {
                    Suplemento s = porId.get(id);
                    if (s == null) {
                        throw new RecursoNoEncontradoException("Suplemento", id);
                    }
                    return s;
                })
                .toList();
    }

    /** Suplementos del ambito del espacio; en una habitacion, un solo regimen; en una sala, solo sus servicios (RF-41). */
    private static void validarSuplementos(List<Suplemento> elegidos, TipoEspacio ambito, Sala sala) {
        for (Suplemento s : elegidos) {
            if (s.getAmbito() != ambito) {
                throw new ReglaNegocioException("El suplemento «" + s.getNombre() + "» no es para "
                        + (ambito == TipoEspacio.HABITACION ? "habitaciones." : "salas."));
            }
            if (sala != null && sala.getServicios().stream().noneMatch(o -> o.getId().equals(s.getId()))) {
                throw new ReglaNegocioException("La sala «" + sala.getNombre() + "» no ofrece «" + s.getNombre() + "».");
            }
        }
        if (ambito == TipoEspacio.HABITACION && elegidos.size() > 1) {
            throw new ReglaNegocioException("Elige un solo régimen para la habitación.");
        }
    }

    /** Noches de la estancia, personas u horas de la sala, segun la unidad del suplemento. */
    static int cantidad(Suplemento s, PeriodoReserva periodo, int personas) {
        return switch (s.getUnidad()) {
            case NOCHE -> Math.max(periodo.noches(), 1);
            case PERSONA -> personas;
            case HORA -> periodo.horas() > 0 ? periodo.horas() : 1;
        };
    }

    // ───────────── Consulta ─────────────

    private Reserva buscar(String localizador, Long usuarioId, boolean personal) {
        String loc = localizador == null ? "" : localizador.strip().toUpperCase();
        // A un cliente, la reserva de otro se le responde como inexistente: no se revela que existe
        return reservas.findByLocalizador(loc)
                .filter(r -> personal || r.getCliente().getId().equals(usuarioId))
                .orElseThrow(() -> new RecursoNoEncontradoException("Reserva", loc));
    }

    private String nuevoLocalizador(Instant ahora) {
        String prefijo = "IMP-" + MES_LOCALIZADOR.format(ahora.atZone(PeriodoReserva.ZONA_HOTEL)) + "-";
        for (int intento = 0; intento < 10; intento++) {
            StringBuilder sb = new StringBuilder(prefijo);
            for (int i = 0; i < 6; i++) {
                sb.append(LETRAS_LOCALIZADOR.charAt(aleatorio.nextInt(LETRAS_LOCALIZADOR.length())));
            }
            String localizador = sb.toString();
            if (!reservas.existsByLocalizador(localizador)) {
                return localizador;
            }
        }
        throw new IllegalStateException("No se ha podido generar un localizador libre");
    }

    static Instant limiteCancelacion(Reserva r) {
        return r.getInicio().minus(PLAZO_CANCELACION);
    }

    // ───────────── Respuesta ─────────────

    /** Lo que se muestra del espacio y del periodo de una reserva. */
    private record Descripcion(ReservaDto.EspacioReservado espacio, Integer noches, Integer horas, Boolean diaCompleto) {
    }

    private Descripcion describir(Reserva r) {
        ZonedDateTime inicio = r.getInicio().atZone(PeriodoReserva.ZONA_HOTEL);
        ZonedDateTime fin = r.getFin().atZone(PeriodoReserva.ZONA_HOTEL);
        Long id = r.getEspacio().getId();
        if (r.getEspacio().getTipo() == TipoEspacio.HABITACION) {
            Habitacion h = habitaciones.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Habitación", id));
            int noches = (int) ChronoUnit.DAYS.between(inicio.toLocalDate(), fin.toLocalDate());
            return new Descripcion(new ReservaDto.EspacioReservado(TipoEspacio.HABITACION, id,
                    "Habitación " + h.getNumero(), h.getTipo().getId(), h.getTipo().getNombre()), noches, null, null);
        }
        Sala s = salas.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Sala", id));
        boolean diaCompleto = Duration.between(inicio, fin).toHours() >= 24;
        int horas = diaCompleto ? CalculadoraPrecios.HORAS_DIA_COMPLETO : (int) Duration.between(inicio, fin).toHours();
        return new Descripcion(new ReservaDto.EspacioReservado(TipoEspacio.SALA, id, s.getNombre(), null, null), null,
                horas, diaCompleto);
    }

    private ReservaDto aDto(Reserva r, Descripcion d, boolean personal) {
        Instant limite = limiteCancelacion(r);
        boolean activa = r.getEstado() != EstadoReserva.CANCELADA;
        boolean sePuedeCancelar = activa && (personal || reloj.instant().isBefore(limite));
        Pago pago = r.getPagos().isEmpty() ? null : r.getPagos().getLast();
        return new ReservaDto(r.getLocalizador(), r.getEstado(), r.getOrigen(), d.espacio(), enHotel(r.getInicio()),
                enHotel(r.getFin()), d.noches(), d.horas(), d.diaCompleto(), r.getPersonas(), r.getPrecioEspacio(),
                r.getSuplementos().stream()
                        .map(l -> new ReservaDto.LineaSuplemento(l.getSuplemento().getId(), l.getSuplemento().getNombre(),
                                l.getSuplemento().getUnidad(), l.getCantidad(), l.getPrecioUnitario(), l.getImporte()))
                        .toList(),
                r.getTotal(),
                pago == null ? null : new ReservaDto.PagoReserva(pago.getMetodo(), pago.getEstado(), pago.getImporte()),
                enHotel(limite), sePuedeCancelar, enHotel(r.getCreadaEn()), enHotel(r.getModificadaEn()),
                enHotel(r.getCanceladaEn()));
    }

    private static DatosReserva datosCorreo(Reserva r, Descripcion d) {
        ZonedDateTime inicio = r.getInicio().atZone(PeriodoReserva.ZONA_HOTEL);
        ZonedDateTime fin = r.getFin().atZone(PeriodoReserva.ZONA_HOTEL);
        String espacio = d.espacio().tipoHabitacion() == null ? d.espacio().nombre()
                : d.espacio().nombre() + " (" + d.espacio().tipoHabitacion() + ")";
        String periodo;
        if (d.noches() != null) {
            periodo = "Del " + DIA.format(inicio) + " (entrada desde las " + HORA.format(inicio) + ") al "
                    + DIA.format(fin) + " (salida hasta las " + HORA.format(fin) + "), " + d.noches()
                    + (d.noches() == 1 ? " noche" : " noches");
        } else if (Boolean.TRUE.equals(d.diaCompleto())) {
            periodo = DIA.format(inicio) + ", día completo";
        } else {
            periodo = DIA.format(inicio) + " de " + HORA.format(inicio) + " a " + HORA.format(fin);
        }
        return new DatosReserva(r.getLocalizador(), espacio, periodo, r.getTotal(),
                DIA_Y_HORA.format(limiteCancelacion(r).atZone(PeriodoReserva.ZONA_HOTEL)));
    }

    private static OffsetDateTime enHotel(Instant instante) {
        return instante == null ? null : instante.atZone(PeriodoReserva.ZONA_HOTEL).toOffsetDateTime();
    }
}
