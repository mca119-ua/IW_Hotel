package es.ua.iw.hotel.catalogo;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.ua.iw.hotel.catalogo.dto.PeriodoTemporadaDto;
import es.ua.iw.hotel.catalogo.dto.PeriodoTemporadaPeticion;
import es.ua.iw.hotel.catalogo.dto.TemporadaDto;
import es.ua.iw.hotel.comun.ConflictoException;
import es.ua.iw.hotel.comun.RecursoNoEncontradoException;
import es.ua.iw.hotel.comun.ReglaNegocioException;
import es.ua.iw.hotel.modelo.Temporada;
import es.ua.iw.hotel.modelo.TemporadaPeriodo;
import es.ua.iw.hotel.repositorio.TemporadaPeriodoRepository;
import es.ua.iw.hotel.repositorio.TemporadaRepository;

/** Las tres temporadas (fijas) y el mantenimiento de sus periodos de fechas. */
@Service
@Transactional
public class TemporadaService {

    private static final LocalDate SIN_LIMITE_INICIO = LocalDate.of(1900, 1, 1);
    private static final LocalDate SIN_LIMITE_FIN = LocalDate.of(9999, 12, 31);

    private final TemporadaRepository temporadas;
    private final TemporadaPeriodoRepository periodos;

    public TemporadaService(TemporadaRepository temporadas, TemporadaPeriodoRepository periodos) {
        this.temporadas = temporadas;
        this.periodos = periodos;
    }

    @Transactional(readOnly = true)
    public List<TemporadaDto> listar() {
        Map<Long, List<PeriodoTemporadaDto>> porTemporada = periodos.findAllByOrderByFechaInicioAsc().stream()
                .collect(Collectors.groupingBy(p -> p.getTemporada().getId(),
                        Collectors.mapping(PeriodoTemporadaDto::de, Collectors.toList())));
        return temporadas.findAllByOrderByIdAsc().stream()
                .map(t -> aDto(t, porTemporada.getOrDefault(t.getId(), List.of())))
                .toList();
    }

    @Transactional(readOnly = true)
    public TemporadaDto obtener(Long id) {
        Temporada t = temporadas.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Temporada", id));
        List<PeriodoTemporadaDto> suyos = periodos.findAllByOrderByFechaInicioAsc().stream()
                .filter(p -> p.getTemporada().getId().equals(id)).map(PeriodoTemporadaDto::de).toList();
        return aDto(t, suyos);
    }

    /** Todos los periodos, o los que tienen algun dia dentro de [desde, hasta]. */
    @Transactional(readOnly = true)
    public List<PeriodoTemporadaDto> listarPeriodos(LocalDate desde, LocalDate hasta) {
        List<TemporadaPeriodo> lista = desde == null && hasta == null ? periodos.findAllByOrderByFechaInicioAsc()
                : periodos.findSolapados(desde == null ? SIN_LIMITE_INICIO : desde,
                        hasta == null ? SIN_LIMITE_FIN : hasta);
        return lista.stream().map(PeriodoTemporadaDto::de).toList();
    }

    @Transactional(readOnly = true)
    public PeriodoTemporadaDto obtenerPeriodo(Long id) {
        return PeriodoTemporadaDto.de(buscarPeriodo(id));
    }

    public PeriodoTemporadaDto crearPeriodo(PeriodoTemporadaPeticion p) {
        comprobar(p, null);
        return PeriodoTemporadaDto.de(periodos.save(new TemporadaPeriodo(temporada(p), p.fechaInicio(), p.fechaFin())));
    }

    public PeriodoTemporadaDto actualizarPeriodo(Long id, PeriodoTemporadaPeticion p) {
        TemporadaPeriodo periodo = buscarPeriodo(id);
        comprobar(p, id);
        periodo.setTemporada(temporada(p));
        periodo.setFechaInicio(p.fechaInicio());
        periodo.setFechaFin(p.fechaFin());
        return PeriodoTemporadaDto.de(periodo);
    }

    /** Las fechas que cubria quedan sin precio. Las reservas ya hechas no cambian (RF-27). */
    public void borrarPeriodo(Long id) {
        periodos.delete(buscarPeriodo(id));
    }

    private Temporada temporada(PeriodoTemporadaPeticion p) {
        return temporadas.findByNivel(p.nivel())
                .orElseThrow(() -> new ReglaNegocioException("No existe la temporada " + p.nivel() + "."));
    }

    private TemporadaPeriodo buscarPeriodo(Long id) {
        return periodos.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Periodo de temporada", id));
    }

    private void comprobar(PeriodoTemporadaPeticion p, Long idActual) {
        if (p.fechaFin().isBefore(p.fechaInicio())) {
            throw new ReglaNegocioException("La fecha de fin no puede ser anterior a la de inicio.");
        }
        periodos.findSolapados(p.fechaInicio(), p.fechaFin()).stream()
                .filter(o -> !o.getId().equals(idActual))
                .findFirst()
                .ifPresent(o -> {
                    throw new ConflictoException("Se solapa con el periodo " + o.getId() + " (" + o.getNivel()
                            + ", del " + o.getFechaInicio() + " al " + o.getFechaFin() + ").");
                });
    }

    private static TemporadaDto aDto(Temporada t, List<PeriodoTemporadaDto> periodos) {
        return new TemporadaDto(t.getId(), t.getNivel(), t.getNombre(), periodos);
    }
}
