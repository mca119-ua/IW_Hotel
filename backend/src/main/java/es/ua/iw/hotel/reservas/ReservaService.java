package es.ua.iw.hotel.reservas;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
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
import es.ua.iw.hotel.modelo.Espacio;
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
import es.ua.iw.hotel.pagos.Tpvv;
import es.ua.iw.hotel.pagos.TpvvException;
import es.ua.iw.hotel.reservas.dto.ModificacionPeticion;
import es.ua.iw.hotel.reservas.dto.ModificacionReserva;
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
 * Reservas web con pago en el hotel o con tarjeta (CU-05). Al crear una reserva se vuelve a comprobar, dentro de la
 * misma transaccion y con el espacio bloqueado, que esta libre (RF-01, RF-02, RF-15); el precio se
 * calcula con las tarifas vigentes y queda congelado en la reserva (RF-16, RF-17, RF-27).
 */
@Service
@Transactional
public class ReservaService {

    /** El cliente puede cancelar por la web hasta 48 h antes de la entrada (CU-15). */
    public static final Duration PLAZO_CANCELACION = Duration.ofHours(48);

    /** Tiempo que se retiene el espacio para pagar con tarjeta (RF-15). */
    public static final Duration PLAZO_PAGO = Duration.ofMinutes(10);

    private static final BigDecimal CERO = new BigDecimal("0.00");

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
    private final Tpvv tpvv;
    private final Clock reloj;
    private final SecureRandom aleatorio = new SecureRandom();

    public ReservaService(ReservaRepository reservas, UsuarioRepository usuarios, TipoHabitacionRepository tipos,
            HabitacionRepository habitaciones, SalaRepository salas, SuplementoRepository suplementos,
            TemporadaPeriodoRepository periodos, DatosEspacios datos, OcupacionEspacios ocupacion,
            ApplicationEventPublisher eventos, Tpvv tpvv, Clock reloj) {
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
        this.tpvv = tpvv;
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
        if (p.esConTarjeta() && !tpvv.disponible()) {
            throw new TpvvException("El pago con tarjeta no está disponible ahora. Puedes elegir el pago en el hotel.");
        }
        Instant ahora = reloj.instant();
        List<Suplemento> elegidos = cargarSuplementos(p.suplementosElegidos());

        Reserva reserva = p.esHabitacion()
                ? reservarHabitacion(p, cliente, cliente, OrigenReserva.WEB, null, elegidos, ahora)
                : reservarSala(p, cliente, cliente, OrigenReserva.WEB, elegidos, ahora);
        if (p.esConTarjeta()) {
            reserva.retenerParaPago(ahora, ahora.plus(PLAZO_PAGO));
        } else {
            reserva.anadirPago(MetodoPago.EN_HOTEL, ahora);
        }
        try {
            reservas.saveAndFlush(reserva);
        } catch (DataIntegrityViolationException e) {
            // Ultima defensa: la restriccion de la BD que impide solapes (no deberia llegar aqui con el bloqueo)
            throw new ConflictoException("El espacio ya no está libre en esas fechas. Vuelve a buscar disponibilidad.");
        }

        Descripcion d = describir(reserva);
        if (!p.esConTarjeta()) { // con tarjeta, el correo sale al aprobarse el pago
            avisar(AvisoReserva.Tipo.CONFIRMADA, reserva, d, CERO);
        }
        return aDto(reserva, d, false);
    }

    /** Pago con tarjeta aprobado: la reserva queda en firme y se avisa al cliente (RF-24). */
    public void confirmarPagada(Reserva reserva) {
        reserva.confirmar();
        avisar(AvisoReserva.Tipo.CONFIRMADA, reserva, describir(reserva), CERO);
    }

    /**
     * Reserva presencial o telefonica creada por recepcion (CU-06, RF-24, RF-26). Reutiliza toda la
     * comprobacion de disponibilidad, aforo, fechas y calculo de precio de la reserva web.
     */
    public ReservaDto crearDesdeRecepcion(ReservaPeticion p, Long habitacionPreferidaId, Usuario cliente,
            Usuario recepcionista, boolean enviarCorreoConfirmacion) {
        Instant ahora = reloj.instant();
        List<Suplemento> elegidos = cargarSuplementos(p.suplementosElegidos());

        Reserva reserva = p.esHabitacion()
                ? reservarHabitacion(p, cliente, recepcionista, OrigenReserva.RECEPCION, habitacionPreferidaId,
                        elegidos, ahora)
                : reservarSala(p, cliente, recepcionista, OrigenReserva.RECEPCION, elegidos, ahora);
        reserva.anadirPago(MetodoPago.EN_HOTEL, ahora);
        try {
            reservas.saveAndFlush(reserva);
        } catch (DataIntegrityViolationException e) {
            throw new ConflictoException("El espacio ya no está libre en esas fechas.");
        }

        Descripcion d = describir(reserva);
        if (enviarCorreoConfirmacion) {
            avisar(AvisoReserva.Tipo.CONFIRMADA, reserva, d, CERO);
        }
        return aDto(reserva, d, true);
    }

    /** Una reserva por su localizador: la del propio cliente o, para el personal, cualquiera. */
    @Transactional(readOnly = true)
    public ReservaDto consultar(String localizador, Long usuarioId, boolean personal) {
        Reserva reserva = buscar(localizador, usuarioId, personal);
        return aDto(reserva, describir(reserva), personal);
    }

    /** Convierte una reserva a DTO con vista de personal (sePuedeCancelar sin limite de 48 h). */
    @Transactional(readOnly = true)
    public ReservaDto aDtoPersonal(Reserva r) {
        return aDto(r, describir(r), true);
    }

    /** Reservas del cliente, de la entrada mas reciente a la mas antigua (CU-16). */
    @Transactional(readOnly = true)
    public List<ReservaDto> deCliente(Long usuarioId) {
        return reservas.findByClienteIdOrderByInicioDesc(usuarioId).stream()
                .map(r -> aDto(r, describir(r), false))
                .toList();
    }

    public ReservaDto cancelar(String localizador, Long usuarioId, boolean personal) {
        return cancelar(localizador, usuarioId, personal, null);
    }

    /**
     * Cancela una reserva y libera el espacio. El cliente solo puede hacerlo hasta 48 h antes de la entrada;
     * el personal, siempre (CU-15). Lo pagado se devuelve y lo pendiente ya no se cobra (RF-25).
     */
    public ReservaDto cancelar(String localizador, Long usuarioId, boolean personal, String motivo) {
        Reserva reserva = buscarParaCambiar(localizador, usuarioId, personal);
        if (reserva.getEstado() == EstadoReserva.CANCELADA) {
            throw new ConflictoException("La reserva " + reserva.getLocalizador() + " ya está cancelada.");
        }
        Instant ahora = reloj.instant();
        boolean sinPagar = reserva.getEstado() == EstadoReserva.PENDIENTE_PAGO;
        if (!sinPagar) { // abandonar el pago se puede siempre
            comprobarPlazo(reserva, personal, ahora);
        }
        reserva.cancelar(ahora, motivo == null || motivo.isBlank() ? null : motivo.strip());
        BigDecimal devolucion = reserva.importePagado();
        reserva.getPagos().forEach(pago -> pago.anularPorCancelacion(ahora));

        Descripcion d = describir(reserva);
        if (!sinPagar) { // no llego a estar confirmada ni a comunicarse
            avisar(AvisoReserva.Tipo.CANCELADA, reserva, d, devolucion);
        }
        return aDto(reserva, d, personal);
    }

    /**
     * Cambia las fechas de una reserva confirmada (CU-15): comprueba que el espacio esta libre (sin contar la
     * propia reserva) y recalcula el precio. En una habitacion se mantiene la misma si esta libre; si no, se
     * asigna otra del mismo tipo. Con {@code simular} solo calcula la diferencia de precio, sin guardar.
     */
    public ModificacionReserva modificar(String localizador, Long usuarioId, boolean personal,
            ModificacionPeticion p, boolean simular) {
        Reserva reserva = buscarParaCambiar(localizador, usuarioId, personal);
        if (reserva.getEstado() != EstadoReserva.CONFIRMADA) {
            throw new ConflictoException("Solo se pueden cambiar las reservas confirmadas.");
        }
        Instant ahora = reloj.instant();
        comprobarPlazo(reserva, personal, ahora);

        Plan plan;
        if (reserva.getEspacio().getTipo() == TipoEspacio.HABITACION) {
            if (p.entrada() == null || p.salida() == null) {
                throw new ReglaNegocioException("Indica las nuevas fechas de entrada y salida.");
            }
            Habitacion actual = habitaciones.findById(reserva.getEspacio().getId()).orElseThrow();
            plan = planHabitacion(actual.getTipo(), p.entrada(), p.salida(), reserva.getPersonas(), reserva.getId(),
                    actual.getId());
        } else {
            if (p.fecha() == null) {
                throw new ReglaNegocioException("Indica la nueva fecha de la sala.");
            }
            Sala sala = salas.findById(reserva.getEspacio().getId()).orElseThrow();
            plan = planSala(sala, p.fecha(), p.horaInicio(), p.horaFin(), Boolean.TRUE.equals(p.diaCompleto()),
                    reserva.getPersonas(), reserva.getId());
        }
        if (plan.periodo().inicio().toInstant().equals(reserva.getInicio())
                && plan.periodo().fin().toInstant().equals(reserva.getFin())) {
            throw new ReglaNegocioException("Las fechas nuevas son las mismas que las de la reserva.");
        }

        BigDecimal totalAnterior = reserva.getTotal();
        BigDecimal totalNuevo = plan.precioEspacio();
        for (var linea : reserva.getSuplementos()) {
            totalNuevo = totalNuevo.add(linea.getPrecioUnitario()
                    .multiply(BigDecimal.valueOf(cantidad(linea.getSuplemento(), plan.periodo(), reserva.getPersonas()))));
        }
        totalNuevo = totalNuevo.setScale(2, RoundingMode.HALF_UP);
        BigDecimal falta = totalNuevo.subtract(reserva.importePagado());
        BigDecimal aDevolver = falta.negate().max(CERO);

        if (!simular) {
            reserva.cambiarPeriodo(plan.espacio(), plan.periodo().inicio().toInstant(), plan.periodo().fin().toInstant(),
                    plan.precioEspacio(), s -> cantidad(s, plan.periodo(), reserva.getPersonas()), ahora);
            try {
                reservas.saveAndFlush(reserva);
            } catch (DataIntegrityViolationException e) {
                throw new ConflictoException("El espacio ya no está libre en esas fechas.");
            }
        }
        Descripcion d = describir(reserva);
        if (!simular) {
            avisar(AvisoReserva.Tipo.MODIFICADA, reserva, d, aDevolver);
        }
        return new ModificacionReserva(simular ? null : aDto(reserva, d, personal), !simular, totalAnterior,
                totalNuevo, totalNuevo.subtract(totalAnterior), aDevolver, falta.max(CERO),
                enHotel(plan.periodo().inicio().toInstant()), enHotel(plan.periodo().fin().toInstant()),
                nombreEspacio(plan.espacio()));
    }

    /** El cliente no puede cancelar ni cambiar con menos de 48 h; el personal, si (CU-15). */
    private static void comprobarPlazo(Reserva reserva, boolean personal, Instant ahora) {
        if (!personal && !ahora.isBefore(limiteCancelacion(reserva))) {
            throw new ReglaNegocioException("Quedan menos de 48 horas para la entrada: para cancelar o cambiar la "
                    + "reserva, llama a recepción.");
        }
    }

    // ───────────── Habitaciones ─────────────

    /** Espacio, periodo y precio del espacio que resultan de reservar (o cambiar a) unas fechas. */
    private record Plan(Espacio espacio, PeriodoReserva periodo, BigDecimal precioEspacio) {
    }

    private Reserva reservarHabitacion(ReservaPeticion p, Usuario cliente, Usuario creadaPor, OrigenReserva origen,
            Long habitacionPreferida, List<Suplemento> elegidos, Instant ahora) {
        TipoHabitacion tipo = tipos.findById(p.tipoHabitacionId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Tipo de habitación", p.tipoHabitacionId()));
        validarSuplementos(elegidos, TipoEspacio.HABITACION, null);
        Plan plan = planHabitacion(tipo, p.entrada(), p.salida(), p.personas(), null, habitacionPreferida);

        Reserva reserva = new Reserva(nuevoLocalizador(ahora), cliente, creadaPor, plan.espacio(), origen,
                plan.periodo().inicio().toInstant(), plan.periodo().fin().toInstant(), p.personas(),
                plan.precioEspacio(), ahora);
        elegidos.forEach(s -> reserva.anadirSuplemento(s, cantidad(s, plan.periodo(), p.personas())));
        return reserva;
    }

    /**
     * Elige una habitacion libre del tipo con plazas suficientes y calcula el precio de cada noche (RF-16).
     * Bloquea las habitaciones candidatas hasta el final de la transaccion antes de comprobar la ocupacion.
     *
     * @param reservaExcluida reserva que no cuenta como ocupacion (la que se esta modificando), o null
     * @param preferida       habitacion que se mantiene si esta libre (la que ya tenia), o null
     */
    private Plan planHabitacion(TipoHabitacion tipo, LocalDate entrada, LocalDate salida, int personas,
            Long reservaExcluida, Long preferida) {
        PeriodoReserva periodo = PeriodoReserva.estancia(entrada, salida, reloj);
        List<Habitacion> delTipo = habitaciones.findAllByOrderByNumeroAsc().stream()
                .filter(Habitacion::isActiva)
                .filter(h -> h.getTipo().getId().equals(tipo.getId()))
                .toList();
        if (delTipo.isEmpty()) {
            throw new RecursoNoEncontradoException("Tipo de habitación", tipo.getId());
        }
        List<Habitacion> conPlazas = delTipo.stream().filter(h -> h.getPlazas() >= personas).toList();
        if (conPlazas.isEmpty()) {
            throw new ReglaNegocioException("Las habitaciones «" + tipo.getNombre() + "» admiten como máximo "
                    + delTipo.stream().mapToInt(Habitacion::getPlazas).max().orElse(0) + " huéspedes.");
        }

        Map<NivelTemporada, BigDecimal> tarifas = datos.preciosDeTipos(List.of(tipo.getId()))
                .getOrDefault(tipo.getId(), Map.of());
        List<PrecioDia> noches = CalculadoraPrecios.noches(entrada, salida,
                periodos.findSolapados(entrada, salida.minusDays(1)), tarifas);
        if (noches == null) {
            throw new ReglaNegocioException("El tipo «" + tipo.getNombre() + "» no tiene tarifa para todas las "
                    + "temporadas de esas fechas.");
        }

        // Comprobacion definitiva con las habitaciones bloqueadas hasta el final de la transaccion
        ocupacion.bloquear(conPlazas.stream().map(Habitacion::getId).toList());
        Set<Long> ocupadas = reservaExcluida == null ? ocupacion.ocupados(periodo.inicio(), periodo.fin())
                : ocupacion.ocupados(periodo.inicio(), periodo.fin(), reservaExcluida);
        List<Habitacion> libres = conPlazas.stream().filter(h -> !ocupadas.contains(h.getId())).toList();
        Habitacion asignada = libres.stream().filter(h -> h.getId().equals(preferida)).findFirst()
                .or(() -> libres.stream()
                        .min(Comparator.comparingInt(Habitacion::getPlazas).thenComparingInt(Habitacion::getNumero)))
                .orElseThrow(() -> new ConflictoException("No quedan habitaciones «" + tipo.getNombre()
                        + "» libres en esas fechas. Vuelve a buscar disponibilidad."));
        return new Plan(asignada.getEspacio(), periodo, CalculadoraPrecios.total(noches));
    }

    // ───────────── Salas ─────────────

    private Reserva reservarSala(ReservaPeticion p, Usuario cliente, Usuario creadaPor, OrigenReserva origen,
            List<Suplemento> elegidos, Instant ahora) {
        Sala sala = salas.findById(p.salaId()).filter(Sala::isActiva)
                .orElseThrow(() -> new RecursoNoEncontradoException("Sala", p.salaId()));
        Plan plan = planSala(sala, p.fecha(), p.horaInicio(), p.horaFin(), p.esDiaCompleto(), p.personas(), null);
        validarSuplementos(elegidos, TipoEspacio.SALA, sala);

        Reserva reserva = new Reserva(nuevoLocalizador(ahora), cliente, creadaPor, plan.espacio(), origen,
                plan.periodo().inicio().toInstant(), plan.periodo().fin().toInstant(), p.personas(),
                plan.precioEspacio(), ahora);
        elegidos.forEach(s -> reserva.anadirSuplemento(s, cantidad(s, plan.periodo(), p.personas())));
        return reserva;
    }

    /** Comprueba aforo (RF-20), tarifa y que la sala este libre en la franja, con la sala bloqueada. */
    private Plan planSala(Sala sala, LocalDate fecha, LocalTime horaInicio, LocalTime horaFin, boolean diaCompleto,
            int personas, Long reservaExcluida) {
        PeriodoReserva periodo = PeriodoReserva.sala(fecha, horaInicio, horaFin, diaCompleto, reloj);
        if (personas > sala.getAforo()) {
            throw new ReglaNegocioException("La sala «" + sala.getNombre() + "» tiene un aforo de " + sala.getAforo()
                    + " personas."); // RF-20
        }
        NivelTemporada nivel = CalculadoraPrecios.nivelDe(fecha, periodos.findSolapados(fecha, fecha));
        BigDecimal precioHora = datos.preciosDeSalas(List.of(sala.getId())).getOrDefault(sala.getId(), Map.of())
                .get(nivel);
        if (precioHora == null) {
            throw new ReglaNegocioException("La sala «" + sala.getNombre() + "» no tiene tarifa para esa temporada.");
        }

        ocupacion.bloquear(List.of(sala.getId()));
        Set<Long> ocupadas = reservaExcluida == null ? ocupacion.ocupados(periodo.inicio(), periodo.fin())
                : ocupacion.ocupados(periodo.inicio(), periodo.fin(), reservaExcluida);
        if (ocupadas.contains(sala.getId())) {
            throw new ConflictoException("La sala «" + sala.getNombre() + "» ya no está libre en esa franja. "
                    + "Vuelve a buscar disponibilidad.");
        }
        return new Plan(sala.getEspacio(), periodo, CalculadoraPrecios.precioSala(precioHora, periodo.horas()));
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

    /** La reserva, bloqueada hasta el final de la transaccion en curso. */
    public Reserva buscarParaCambiar(String localizador, Long usuarioId, boolean personal) {
        reservas.bloquear(normalizar(localizador));
        return buscar(localizador, usuarioId, personal);
    }

    private static String normalizar(String localizador) {
        return localizador == null ? "" : localizador.strip().toUpperCase();
    }

    private Reserva buscar(String localizador, Long usuarioId, boolean personal) {
        String loc = normalizar(localizador);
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
        boolean sePuedeCancelar = activa && (personal || r.getEstado() == EstadoReserva.PENDIENTE_PAGO
                || reloj.instant().isBefore(limite));
        Pago pago = r.pagoActual();
        return new ReservaDto(r.getLocalizador(), r.getEstado(), r.getOrigen(), d.espacio(), enHotel(r.getInicio()),
                enHotel(r.getFin()), d.noches(), d.horas(), d.diaCompleto(), r.getPersonas(), r.getPrecioEspacio(),
                r.getSuplementos().stream()
                        .map(l -> new ReservaDto.LineaSuplemento(l.getSuplemento().getId(), l.getSuplemento().getNombre(),
                                l.getSuplemento().getUnidad(), l.getCantidad(), l.getPrecioUnitario(), l.getImporte()))
                        .toList(),
                r.getTotal(),
                pago == null ? null : new ReservaDto.PagoReserva(pago.getMetodo(), pago.getEstado(), pago.getImporte(),
                        dosDecimales(r.importePagado()), dosDecimales(r.importePendiente()),
                        dosDecimales(r.importeDevuelto().subtract(r.importeEnDevolucion())),
                        dosDecimales(r.importeEnDevolucion()), enHotel(r.getRetenidaHasta())),
                enHotel(limite), sePuedeCancelar, enHotel(r.getCreadaEn()), enHotel(r.getModificadaEn()),
                enHotel(r.getCanceladaEn()), r.getMotivoCancelacion());
    }

    private static BigDecimal dosDecimales(BigDecimal importe) {
        return importe.setScale(2, RoundingMode.HALF_UP);
    }

    private static DatosReserva datosCorreo(Reserva r, Descripcion d, BigDecimal devolucion) {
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
        return new DatosReserva(r.getLocalizador(), espacio, periodo, r.getTotal(), devolucion, r.importePendiente(),
                DIA_Y_HORA.format(limiteCancelacion(r).atZone(PeriodoReserva.ZONA_HOTEL)));
    }

    /** Correo al cliente cuando la transaccion se confirme (CorreoReservas). */
    private void avisar(AvisoReserva.Tipo tipo, Reserva reserva, Descripcion d, BigDecimal devolucion) {
        Usuario cliente = reserva.getCliente();
        eventos.publishEvent(new AvisoReserva(tipo, cliente.getEmail(), cliente.getNombre(),
                datosCorreo(reserva, d, devolucion)));
    }

    private String nombreEspacio(Espacio espacio) {
        if (espacio.getTipo() == TipoEspacio.HABITACION) {
            return habitaciones.findById(espacio.getId()).map(h -> "Habitación " + h.getNumero()).orElse("Habitación");
        }
        return salas.findById(espacio.getId()).map(Sala::getNombre).orElse("Sala");
    }

    private static OffsetDateTime enHotel(Instant instante) {
        return instante == null ? null : instante.atZone(PeriodoReserva.ZONA_HOTEL).toOffsetDateTime();
    }
}
