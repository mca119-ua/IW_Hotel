package es.ua.iw.hotel.disponibilidad;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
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
import es.ua.iw.hotel.catalogo.dto.TarifasDto;
import es.ua.iw.hotel.catalogo.dto.TipoHabitacionDto;
import es.ua.iw.hotel.comun.OcupacionEspacios;
import es.ua.iw.hotel.disponibilidad.dto.DisponibilidadHabitaciones;
import es.ua.iw.hotel.disponibilidad.dto.DisponibilidadSalas;
import es.ua.iw.hotel.disponibilidad.dto.OpcionHabitacion;
import es.ua.iw.hotel.disponibilidad.dto.OpcionSala;
import es.ua.iw.hotel.disponibilidad.dto.PrecioDia;
import es.ua.iw.hotel.modelo.Habitacion;
import es.ua.iw.hotel.modelo.NivelTemporada;
import es.ua.iw.hotel.modelo.Sala;
import es.ua.iw.hotel.modelo.TemporadaPeriodo;
import es.ua.iw.hotel.repositorio.HabitacionRepository;
import es.ua.iw.hotel.repositorio.SalaRepository;
import es.ua.iw.hotel.repositorio.TemporadaPeriodoRepository;

/**
 * Busqueda de espacios libres con su precio (CU-04, RF-04). Un espacio esta libre si esta activo,
 * no tiene un bloqueo activo (RF-01), ni una reserva confirmada o retenida para pago (RF-02, RF-15)
 * que se solape con el periodo pedido.
 */
@Service
@Transactional(readOnly = true)
public class DisponibilidadService {

    public static final ZoneId ZONA_HOTEL = PeriodoReserva.ZONA_HOTEL;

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
    private final TemporadaPeriodoRepository periodos;
    private final OcupacionEspacios ocupacion;
    private final DatosEspacios datos;
    private final SalaService salaService;
    private final Clock reloj;

    public DisponibilidadService(HabitacionRepository habitaciones, SalaRepository salas,
            TemporadaPeriodoRepository periodos, OcupacionEspacios ocupacion, DatosEspacios datos, SalaService salaService,
            Clock reloj) {
        this.habitaciones = habitaciones;
        this.salas = salas;
        this.periodos = periodos;
        this.ocupacion = ocupacion;
        this.datos = datos;
        this.salaService = salaService;
        this.reloj = reloj;
    }

    public DisponibilidadHabitaciones habitaciones(ConsultaHabitaciones c) {
        PeriodoReserva periodo = PeriodoReserva.estancia(c.entrada(), c.salida(), reloj);
        int noches = periodo.noches();
        Set<Long> ocupados = ocupacion.ocupados(periodo.inicio(), periodo.fin());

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

        // El precio depende del tipo de habitacion y de la temporada de cada noche
        Map<Long, Map<NivelTemporada, BigDecimal>> tarifasPorTipo = datos.preciosDeTipos(
                libres.stream().map(h -> h.getTipo().getId()).distinct().toList());
        List<TemporadaPeriodo> periodosEstancia = periodos.findSolapados(c.entrada(), c.salida().minusDays(1));

        // Agrupa por tipo, quedandose con la habitacion mas barata de cada uno
        Map<Long, List<Candidata>> porTipo = new LinkedHashMap<>();
        for (Habitacion h : libres) {
            List<PrecioDia> lineas = CalculadoraPrecios.noches(c.entrada(), c.salida(), periodosEstancia,
                    tarifasPorTipo.getOrDefault(h.getTipo().getId(), Map.of()));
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
        Map<Long, TarifasDto> tarifasDeTipos = datos.tarifasDeTipos(porTipo.keySet());

        List<OpcionHabitacion> resultados = representantes.stream()
                .map(r -> {
                    Habitacion h = r.habitacion();
                    return new OpcionHabitacion(TipoHabitacionDto.de(h.getTipo(), tarifasDeTipos.get(h.getTipo().getId())),
                            h.getPlazas(), h.getVistas(),
                            h.getSuperficieM2(), porTipo.get(h.getTipo().getId()).size(), r.total(),
                            CalculadoraPrecios.media(r.total(), noches), r.noches(),
                            fotoPrincipal(fotos.get(h.getId())));
                })
                .sorted(Comparator.comparing(OpcionHabitacion::precioTotal))
                .toList();
        return new DisponibilidadHabitaciones(c.entrada(), c.salida(), noches, c.huespedes(), resultados);
    }

    public DisponibilidadSalas salas(ConsultaSalas c) {
        PeriodoReserva periodo = PeriodoReserva.sala(c.fecha(), c.horaInicio(), c.horaFin(), c.diaCompleto(), reloj);
        int horas = periodo.horas();

        NivelTemporada nivel = CalculadoraPrecios.nivelDe(c.fecha(), periodos.findSolapados(c.fecha(), c.fecha()));
        Set<Long> ocupados = ocupacion.ocupados(periodo.inicio(), periodo.fin());

        List<Sala> libres = salas.findAllByOrderByNombreAsc().stream()
                .filter(Sala::isActiva)
                .filter(s -> !ocupados.contains(s.getId()))
                .filter(s -> s.getAforo() >= c.asistentes()) // RF-20
                .filter(s -> SalaService.tieneEquipamiento(s, c.equipamiento()))
                .toList();
        Map<Long, Map<NivelTemporada, BigDecimal>> tarifasPorEspacio = datos.preciosDeSalas(
                libres.stream().map(Sala::getId).toList());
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

    private static String fotoPrincipal(List<FotoDto> fotos) {
        if (fotos == null || fotos.isEmpty()) {
            return null;
        }
        return fotos.stream().filter(FotoDto::principal).findFirst().orElse(fotos.getFirst()).url();
    }
}
