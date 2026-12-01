package es.ua.iw.hotel.disponibilidad;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.ua.iw.hotel.catalogo.DatosEspacios;
import es.ua.iw.hotel.catalogo.SalaService;
import es.ua.iw.hotel.catalogo.dto.FotoDto;
import es.ua.iw.hotel.catalogo.dto.SalaDto;
import es.ua.iw.hotel.catalogo.dto.TipoHabitacionDto;
import es.ua.iw.hotel.comun.OcupacionEspacios;
import es.ua.iw.hotel.comun.ReglaNegocioException;
import es.ua.iw.hotel.disponibilidad.dto.DisponibilidadHabitaciones;
import es.ua.iw.hotel.disponibilidad.dto.DisponibilidadSalas;
import es.ua.iw.hotel.disponibilidad.dto.OpcionHabitacion;
import es.ua.iw.hotel.disponibilidad.dto.OpcionSala;
import es.ua.iw.hotel.disponibilidad.dto.PrecioDia;
import es.ua.iw.hotel.modelo.Habitacion;
import es.ua.iw.hotel.modelo.NivelTemporada;
import es.ua.iw.hotel.modelo.Sala;
import es.ua.iw.hotel.modelo.Tarifa;
import es.ua.iw.hotel.modelo.Temporada;
import es.ua.iw.hotel.repositorio.HabitacionRepository;
import es.ua.iw.hotel.repositorio.SalaRepository;
import es.ua.iw.hotel.repositorio.TarifaRepository;
import es.ua.iw.hotel.repositorio.TemporadaRepository;

/**
 * Busqueda de espacios libres con su precio (CU-04, RF-04). Un espacio esta libre si esta activo,
 * no tiene un bloqueo activo (RF-01), ni una reserva confirmada o retenida para pago (RF-02, RF-15)
 * que se solape con el periodo pedido.
 */
@Service
@Transactional(readOnly = true)
public class DisponibilidadService {

    public static final ZoneId ZONA_HOTEL = ZoneId.of("Europe/Madrid");
    /** Entrada a partir de las 15:00 y salida hasta las 12:00 (docs/Diagramas.md). */
    public static final LocalTime HORA_ENTRADA = LocalTime.of(15, 0);
    public static final LocalTime HORA_SALIDA = LocalTime.of(12, 0);
    public static final int MAX_NOCHES = 60;

    public record ConsultaHabitaciones(LocalDate entrada, LocalDate salida, int huespedes, Long tipoId,
            String vistas, Integer planta, BigDecimal precioMax) {
    }

    public record ConsultaSalas(LocalDate fecha, LocalTime horaInicio, LocalTime horaFin, boolean diaCompleto,
            int asistentes, List<String> equipamiento) {
    }

    private record Candidata(Habitacion habitacion, List<PrecioDia> noches, BigDecimal total) {
    }

    private final HabitacionRepository habitaciones;
    private final SalaRepository salas;
    private final TarifaRepository tarifas;
    private final TemporadaRepository temporadas;
    private final OcupacionEspacios ocupacion;
    private final DatosEspacios datos;
    private final SalaService salaService;
    private final Clock reloj;

    public DisponibilidadService(HabitacionRepository habitaciones, SalaRepository salas, TarifaRepository tarifas,
            TemporadaRepository temporadas, OcupacionEspacios ocupacion, DatosEspacios datos, SalaService salaService,
            Clock reloj) {
        this.habitaciones = habitaciones;
        this.salas = salas;
        this.tarifas = tarifas;
        this.temporadas = temporadas;
        this.ocupacion = ocupacion;
        this.datos = datos;
        this.salaService = salaService;
        this.reloj = reloj;
    }

    public DisponibilidadHabitaciones habitaciones(ConsultaHabitaciones c) {
        LocalDate hoy = LocalDate.now(reloj.withZone(ZONA_HOTEL));
        if (c.entrada().isBefore(hoy)) {
            throw new ReglaNegocioException("La fecha de entrada no puede ser pasada.");
        }
        if (!c.salida().isAfter(c.entrada())) {
            throw new ReglaNegocioException("La fecha de salida debe ser posterior a la de entrada.");
        }
        int noches = (int) ChronoUnit.DAYS.between(c.entrada(), c.salida());
        if (noches > MAX_NOCHES) {
            throw new ReglaNegocioException("La estancia no puede superar " + MAX_NOCHES + " noches.");
        }

        OffsetDateTime inicio = enHotel(c.entrada().atTime(HORA_ENTRADA));
        OffsetDateTime fin = enHotel(c.salida().atTime(HORA_SALIDA));
        Set<Long> ocupados = ocupacion.ocupados(inicio, fin);

        List<Habitacion> libres = habitaciones.findAllByOrderByNumeroAsc().stream()
                .filter(Habitacion::isActiva)
                .filter(h -> !ocupados.contains(h.getId()))
                .filter(h -> h.getPlazas() >= c.huespedes())
                .filter(h -> c.tipoId() == null || h.getTipo().getId().equals(c.tipoId()))
                .filter(h -> c.planta() == null || h.getPlanta() == c.planta())
                .filter(h -> c.vistas() == null || c.vistas().equalsIgnoreCase(h.getVistas()))
                .toList();
        if (libres.isEmpty()) {
            return new DisponibilidadHabitaciones(c.entrada(), c.salida(), noches, c.huespedes(), List.of());
        }

        Map<Long, Map<NivelTemporada, BigDecimal>> tarifasPorEspacio = tarifas(libres.stream().map(Habitacion::getId).toList());
        List<Temporada> temporadasEstancia = temporadas.findSolapadas(c.entrada(), c.salida().minusDays(1));

        // Agrupa por tipo, quedandose con la habitacion mas barata de cada uno
        Map<Long, List<Candidata>> porTipo = new LinkedHashMap<>();
        for (Habitacion h : libres) {
            List<PrecioDia> lineas = CalculadoraPrecios.noches(c.entrada(), c.salida(), temporadasEstancia,
                    tarifasPorEspacio.getOrDefault(h.getId(), Map.of()));
            if (lineas == null) {
                continue; // sin tarifa para alguna temporada: no se puede ofrecer
            }
            BigDecimal total = CalculadoraPrecios.total(lineas);
            if (c.precioMax() != null && CalculadoraPrecios.media(total, noches).compareTo(c.precioMax()) > 0) {
                continue;
            }
            porTipo.computeIfAbsent(h.getTipo().getId(), k -> new ArrayList<>()).add(new Candidata(h, lineas, total));
        }

        List<Candidata> representantes = porTipo.values().stream()
                .map(l -> l.stream().min(Comparator.comparing(Candidata::total)).orElseThrow())
                .toList();
        Map<Long, List<FotoDto>> fotos = datos.fotosDeEspacios(
                representantes.stream().map(r -> r.habitacion().getId()).toList());

        List<OpcionHabitacion> resultados = representantes.stream()
                .map(r -> {
                    Habitacion h = r.habitacion();
                    return new OpcionHabitacion(TipoHabitacionDto.de(h.getTipo()), h.getPlazas(), h.getVistas(),
                            h.getSuperficieM2(), porTipo.get(h.getTipo().getId()).size(), r.total(),
                            CalculadoraPrecios.media(r.total(), noches), r.noches(),
                            fotoPrincipal(fotos.get(h.getId())));
                })
                .sorted(Comparator.comparing(OpcionHabitacion::precioTotal))
                .toList();
        return new DisponibilidadHabitaciones(c.entrada(), c.salida(), noches, c.huespedes(), resultados);
    }

    public DisponibilidadSalas salas(ConsultaSalas c) {
        LocalDateTime ahora = LocalDateTime.now(reloj.withZone(ZONA_HOTEL));
        LocalDate hoy = ahora.toLocalDate();
        if (c.fecha().isBefore(hoy)) {
            throw new ReglaNegocioException("La fecha no puede ser pasada.");
        }

        LocalDateTime inicio;
        LocalDateTime fin;
        int horas;
        if (c.diaCompleto()) {
            if (c.fecha().equals(hoy)) {
                throw new ReglaNegocioException("Para hoy solo se puede reservar por horas.");
            }
            inicio = c.fecha().atStartOfDay();
            fin = c.fecha().plusDays(1).atStartOfDay();
            horas = CalculadoraPrecios.HORAS_DIA_COMPLETO;
        } else {
            if (c.horaInicio() == null || c.horaFin() == null) {
                throw new ReglaNegocioException("Indica horaInicio y horaFin, o diaCompleto=true.");
            }
            if (c.horaInicio().getMinute() != 0 || c.horaFin().getMinute() != 0) {
                throw new ReglaNegocioException("Las salas se reservan por horas completas (p. ej. 09:00 a 13:00).");
            }
            if (!c.horaFin().isAfter(c.horaInicio())) {
                throw new ReglaNegocioException("La hora de fin debe ser posterior a la de inicio.");
            }
            inicio = c.fecha().atTime(c.horaInicio());
            fin = c.fecha().atTime(c.horaFin());
            if (inicio.isBefore(ahora)) {
                throw new ReglaNegocioException("La hora de inicio ya ha pasado.");
            }
            horas = (int) ChronoUnit.HOURS.between(inicio, fin);
        }

        NivelTemporada nivel = CalculadoraPrecios.nivelDe(c.fecha(), temporadas.findSolapadas(c.fecha(), c.fecha()));
        Set<Long> ocupados = ocupacion.ocupados(enHotel(inicio), enHotel(fin));

        List<Sala> libres = salas.findAllByOrderByNombreAsc().stream()
                .filter(Sala::isActiva)
                .filter(s -> !ocupados.contains(s.getId()))
                .filter(s -> s.getAforo() >= c.asistentes()) // RF-20
                .filter(s -> SalaService.tieneEquipamiento(s, c.equipamiento()))
                .toList();
        Map<Long, Map<NivelTemporada, BigDecimal>> tarifasPorEspacio = tarifas(libres.stream().map(Sala::getId).toList());
        Map<Long, SalaDto> dtos = new HashMap<>();
        salaService.aDtos(libres).forEach(d -> dtos.put(d.id(), d));

        List<OpcionSala> resultados = libres.stream()
                .filter(s -> tarifasPorEspacio.getOrDefault(s.getId(), Map.of()).get(nivel) != null)
                .map(s -> {
                    BigDecimal precioHora = tarifasPorEspacio.get(s.getId()).get(nivel);
                    return new OpcionSala(dtos.get(s.getId()), nivel, precioHora,
                            CalculadoraPrecios.precioSala(precioHora, horas));
                })
                .sorted(Comparator.comparing(OpcionSala::precioTotal).thenComparing(o -> o.sala().nombre()))
                .toList();
        return new DisponibilidadSalas(c.fecha(), c.diaCompleto() ? null : c.horaInicio(),
                c.diaCompleto() ? null : c.horaFin(), c.diaCompleto(), horas, c.asistentes(), resultados);
    }

    private Map<Long, Map<NivelTemporada, BigDecimal>> tarifas(List<Long> espacioIds) {
        Map<Long, Map<NivelTemporada, BigDecimal>> resultado = new HashMap<>();
        if (espacioIds.isEmpty()) {
            return resultado;
        }
        for (Tarifa t : tarifas.findByEspacioIdIn(espacioIds)) {
            resultado.computeIfAbsent(t.getEspacioId(), k -> new EnumMap<>(NivelTemporada.class))
                    .put(t.getNivel(), t.getPrecio());
        }
        return resultado;
    }

    private static String fotoPrincipal(List<FotoDto> fotos) {
        if (fotos == null || fotos.isEmpty()) {
            return null;
        }
        return fotos.stream().filter(FotoDto::principal).findFirst().orElse(fotos.getFirst()).url();
    }

    private static OffsetDateTime enHotel(LocalDateTime local) {
        return local.atZone(ZONA_HOTEL).toOffsetDateTime();
    }
}
