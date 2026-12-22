package es.ua.iw.hotel.recepcion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.ua.iw.hotel.comun.ConflictoException;
import es.ua.iw.hotel.comun.RecursoNoEncontradoException;
import es.ua.iw.hotel.comun.ReglaNegocioException;
import es.ua.iw.hotel.disponibilidad.PeriodoReserva;
import es.ua.iw.hotel.modelo.Bloqueo;
import es.ua.iw.hotel.modelo.EstadoReserva;
import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.Habitacion;
import es.ua.iw.hotel.modelo.Pago;
import es.ua.iw.hotel.modelo.Reserva;
import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.modelo.Sala;
import es.ua.iw.hotel.modelo.TipoEspacio;
import es.ua.iw.hotel.modelo.Usuario;
import es.ua.iw.hotel.recepcion.dto.BloqueoDto;
import es.ua.iw.hotel.recepcion.dto.ClienteAlojadoDto;
import es.ua.iw.hotel.recepcion.dto.ClienteRecepcionDto;
import es.ua.iw.hotel.recepcion.dto.CobroDto;
import es.ua.iw.hotel.recepcion.dto.CobroPeticion;
import es.ua.iw.hotel.recepcion.dto.PanelDiaDto;
import es.ua.iw.hotel.recepcion.dto.ReservaRecepcionDetalleDto;
import es.ua.iw.hotel.recepcion.dto.ReservaRecepcionDto.ResumenUsuario;
import es.ua.iw.hotel.repositorio.BloqueoRepository;
import es.ua.iw.hotel.repositorio.HabitacionRepository;
import es.ua.iw.hotel.repositorio.ReservaRepository;
import es.ua.iw.hotel.repositorio.SalaRepository;
import es.ua.iw.hotel.repositorio.UsuarioRepository;
import es.ua.iw.hotel.reservas.ReservaService;

/**
 * Panel del dia, buscador de reservas, directorio de clientes, clientes alojados y cobros en el hotel
 * desde recepcion (CU-21, CU-22, RF-13, RF-26, RF-36, RF-37).
 */
@Service
@Transactional
public class RecepcionPanelService {

    private final ReservaRepository reservas;
    private final ReservaService reservaService;
    private final BloqueoRepository bloqueos;
    private final RecepcionService recepcionService;
    private final HabitacionRepository habitaciones;
    private final SalaRepository salas;
    private final UsuarioRepository usuarios;
    private final Clock reloj;

    public RecepcionPanelService(ReservaRepository reservas, ReservaService reservaService,
            BloqueoRepository bloqueos, RecepcionService recepcionService, HabitacionRepository habitaciones,
            SalaRepository salas, UsuarioRepository usuarios, Clock reloj) {
        this.reservas = reservas;
        this.reservaService = reservaService;
        this.bloqueos = bloqueos;
        this.recepcionService = recepcionService;
        this.habitaciones = habitaciones;
        this.salas = salas;
        this.usuarios = usuarios;
        this.reloj = reloj;
    }

    /** Panel del dia: llegadas, salidas, ocupacion y espacios bloqueados (CU-21, RF-13). */
    @Transactional(readOnly = true)
    public PanelDiaDto panel(LocalDate fechaOpcional) {
        LocalDate dia = fechaOpcional != null ? fechaOpcional : LocalDate.now(reloj.withZone(PeriodoReserva.ZONA_HOTEL));
        Instant inicioDia = dia.atStartOfDay(PeriodoReserva.ZONA_HOTEL).toInstant();
        Instant finDia = dia.plusDays(1).atStartOfDay(PeriodoReserva.ZONA_HOTEL).toInstant();

        List<Reserva> activasDia = reservas.findNoCanceladasEnRango(inicioDia, finDia);
        List<Bloqueo> bloqueosDia = bloqueos.findActivosEnRango(inicioDia, finDia);

        List<ReservaRecepcionDetalleDto> llegadas = activasDia.stream()
                .filter(r -> enDiaHotel(r.getInicio()).equals(dia))
                .map(this::aDetalle)
                .toList();
        List<ReservaRecepcionDetalleDto> salidas = activasDia.stream()
                .filter(r -> enDiaHotel(r.getFin()).equals(dia))
                .map(this::aDetalle)
                .toList();

        int habitacionesTotales = (int) habitaciones.findAllByOrderByNumeroAsc().stream()
                .filter(Habitacion::isActiva).count();
        int salasTotales = (int) salas.findAllByOrderByNombreAsc().stream()
                .filter(Sala::isActiva).count();

        Set<Long> habOcupadas = activasDia.stream()
                .filter(r -> r.getEspacio().getTipo() == TipoEspacio.HABITACION)
                .map(r -> r.getEspacio().getId()).collect(Collectors.toSet());
        Set<Long> salasOcupadas = activasDia.stream()
                .filter(r -> r.getEspacio().getTipo() == TipoEspacio.SALA)
                .map(r -> r.getEspacio().getId()).collect(Collectors.toSet());
        Set<Long> habBloqueadas = bloqueosDia.stream()
                .filter(b -> b.getEspacio().getTipo() == TipoEspacio.HABITACION)
                .map(b -> b.getEspacio().getId()).collect(Collectors.toSet());
        Set<Long> salasBloqueadas = bloqueosDia.stream()
                .filter(b -> b.getEspacio().getTipo() == TipoEspacio.SALA)
                .map(b -> b.getEspacio().getId()).collect(Collectors.toSet());

        List<BloqueoDto> bloqueosDto = bloqueosDia.stream().map(recepcionService::aBloqueoDto).toList();
        PanelDiaDto.OcupacionDia ocupacion = new PanelDiaDto.OcupacionDia(habitacionesTotales, habOcupadas.size(),
                habBloqueadas.size(), salasTotales, salasOcupadas.size(), salasBloqueadas.size());

        return new PanelDiaDto(dia, llegadas, salidas, ocupacion, bloqueosDto);
    }

    /**
     * Buscador de reservas con filtros combinables: localizador, cliente (nombre/apellidos/correo),
     * telefono, estado, fecha de entrada y tipo de espacio (CU-21, RF-26, RF-36).
     */
    @Transactional(readOnly = true)
    public List<ReservaRecepcionDetalleDto> buscarReservas(String localizador, String cliente, String telefono,
            EstadoReserva estado, LocalDate entrada, TipoEspacio tipo) {
        String loc = normalizar(localizador);
        String cli = normalizar(cliente);
        String tel = normalizar(telefono);

        return reservas.findAllParaRecepcion().stream()
                .filter(r -> loc == null || r.getLocalizador().toLowerCase(Locale.ROOT).contains(loc))
                .filter(r -> cli == null || coincideCliente(r.getCliente(), cli))
                .filter(r -> tel == null || (r.getCliente().getTelefono() != null
                        && r.getCliente().getTelefono().toLowerCase(Locale.ROOT).contains(tel)))
                .filter(r -> estado == null || r.getEstado() == estado)
                .filter(r -> entrada == null || enDiaHotel(r.getInicio()).equals(entrada))
                .filter(r -> tipo == null || r.getEspacio().getTipo() == tipo)
                .map(this::aDetalle)
                .toList();
    }

    /** Directorio de clientes no eliminados, con filtro opcional por nombre, correo o telefono. */
    @Transactional(readOnly = true)
    public List<ClienteRecepcionDto> listarClientes(String buscar) {
        String filtro = normalizar(buscar);
        List<Usuario> clientes = usuarios.findByRolAndEstadoNotOrderByApellidosAscNombreAsc(Rol.CLIENTE,
                EstadoUsuario.DESACTIVADO);
        Map<Long, List<Reserva>> reservasPorCliente = reservas.findAllParaRecepcion().stream()
                .collect(Collectors.groupingBy(r -> r.getCliente().getId()));

        return clientes.stream()
                .filter(u -> filtro == null || coincideCliente(u, filtro)
                        || (u.getTelefono() != null && u.getTelefono().toLowerCase(Locale.ROOT).contains(filtro)))
                .map(u -> {
                    List<Reserva> delCliente = reservasPorCliente.getOrDefault(u.getId(), List.of());
                    BigDecimal pendiente = delCliente.stream()
                            .map(Reserva::importePendiente)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    return new ClienteRecepcionDto(u.getId(), u.getNombre(), u.getApellidos(), u.getEmail(),
                            u.getTelefono(), u.getNacionalidad(), u.getCiudad(), u.getPaisResidencia(), u.getEstado(),
                            u.isEmailConfirmado(), delCliente.size(), pendiente);
                })
                .toList();
    }

    /** Clientes con alguna reserva no cancelada en curso hoy, con su importe pendiente (CU-22, RF-37). */
    @Transactional(readOnly = true)
    public List<ClienteAlojadoDto> clientesAlojados(LocalDate fechaOpcional) {
        LocalDate dia = fechaOpcional != null ? fechaOpcional : LocalDate.now(reloj.withZone(PeriodoReserva.ZONA_HOTEL));
        Instant inicioDia = dia.atStartOfDay(PeriodoReserva.ZONA_HOTEL).toInstant();
        Instant finDia = dia.plusDays(1).atStartOfDay(PeriodoReserva.ZONA_HOTEL).toInstant();

        Map<Long, List<Reserva>> porCliente = new LinkedHashMap<>();
        for (Reserva r : reservas.findNoCanceladasEnRango(inicioDia, finDia)) {
            porCliente.computeIfAbsent(r.getCliente().getId(), k -> new java.util.ArrayList<>()).add(r);
        }

        return porCliente.values().stream()
                .map(lista -> {
                    Usuario cliente = lista.getFirst().getCliente();
                    List<ReservaRecepcionDetalleDto> detalles = lista.stream().map(this::aDetalle).toList();
                    BigDecimal pendienteTotal = lista.stream()
                            .map(Reserva::importePendiente)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    return new ClienteAlojadoDto(ResumenUsuario.de(cliente), detalles, pendienteTotal);
                })
                .sorted(Comparator.comparing(c -> (c.cliente().apellidos() + " " + c.cliente().nombre())
                        .toLowerCase(Locale.ROOT)))
                .toList();
    }

    /** Reservas activas con importe pendiente de cobro (CU-22, RF-37). */
    @Transactional(readOnly = true)
    public List<ReservaRecepcionDetalleDto> pagosPendientes() {
        return reservas.findAllParaRecepcion().stream()
                .filter(r -> r.getEstado() != EstadoReserva.CANCELADA && r.importePendiente().signum() > 0)
                .map(this::aDetalle)
                .toList();
    }

    /**
     * Registra un cobro en el hotel (metodo EN_HOTEL, estado PAGADO) sobre una reserva activa (CU-22, RF-37).
     * Si no se indica importe, cobra el total pendiente.
     */
    public CobroDto registrarCobro(String localizador, CobroPeticion peticion) {
        String loc = localizador == null ? "" : localizador.strip().toUpperCase(Locale.ROOT);
        reservas.bloquear(loc);
        Reserva reserva = reservas.findByLocalizador(loc)
                .orElseThrow(() -> new RecursoNoEncontradoException("Reserva", loc));
        if (reserva.getEstado() == EstadoReserva.CANCELADA) {
            throw new ConflictoException("No se puede cobrar una reserva cancelada.");
        }
        if (reserva.getEstado() == EstadoReserva.PENDIENTE_PAGO) {
            throw new ConflictoException("El cliente está pagando esta reserva con tarjeta: no se puede cobrar en el "
                    + "hotel.");
        }
        BigDecimal pendiente = reserva.importePendiente();
        if (pendiente.signum() <= 0) {
            throw new ConflictoException("La reserva " + reserva.getLocalizador() + " ya está completamente pagada.");
        }
        BigDecimal importe = (peticion == null || peticion.importe() == null)
                ? pendiente
                : peticion.importe().setScale(2, RoundingMode.HALF_UP);
        if (importe.signum() <= 0) {
            throw new ReglaNegocioException("El importe a cobrar debe ser mayor que 0.");
        }
        if (importe.compareTo(pendiente) > 0) {
            throw new ReglaNegocioException("El importe (" + importe + " €) supera el pendiente de cobro ("
                    + pendiente + " €).");
        }

        Instant ahora = reloj.instant();
        Pago cobro = reserva.registrarCobroEnHotel(importe, ahora);
        reservas.saveAndFlush(reserva);

        return new CobroDto(cobro.getId(), reserva.getLocalizador(), cobro.getMetodo(), cobro.getEstado(),
                cobro.getImporte(), enHotel(cobro.getFecha()), reserva.getTotal(), reserva.importePagado(),
                reserva.importePendiente());
    }

    private ReservaRecepcionDetalleDto aDetalle(Reserva r) {
        return new ReservaRecepcionDetalleDto(reservaService.aDtoPersonal(r), ResumenUsuario.de(r.getCliente()),
                ResumenUsuario.de(r.getCreadaPor()), r.importePagado(), r.importePendiente());
    }

    private static boolean coincideCliente(Usuario u, String filtro) {
        String nombreCompleto = (u.getNombre() + " " + u.getApellidos()).toLowerCase(Locale.ROOT);
        return nombreCompleto.contains(filtro) || u.getEmail().toLowerCase(Locale.ROOT).contains(filtro);
    }

    private static String normalizar(String s) {
        return s == null || s.isBlank() ? null : s.strip().toLowerCase(Locale.ROOT);
    }

    private static LocalDate enDiaHotel(Instant instante) {
        return instante.atZone(PeriodoReserva.ZONA_HOTEL).toLocalDate();
    }

    private static OffsetDateTime enHotel(Instant instante) {
        return instante == null ? null : instante.atZone(PeriodoReserva.ZONA_HOTEL).toOffsetDateTime();
    }
}
