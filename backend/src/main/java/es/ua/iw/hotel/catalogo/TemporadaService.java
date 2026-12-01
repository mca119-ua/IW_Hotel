package es.ua.iw.hotel.catalogo;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.ua.iw.hotel.catalogo.dto.TemporadaDto;
import es.ua.iw.hotel.catalogo.dto.TemporadaPeticion;
import es.ua.iw.hotel.comun.ConflictoException;
import es.ua.iw.hotel.comun.RecursoNoEncontradoException;
import es.ua.iw.hotel.comun.ReglaNegocioException;
import es.ua.iw.hotel.modelo.Temporada;
import es.ua.iw.hotel.repositorio.TemporadaRepository;

@Service
@Transactional
public class TemporadaService {

    private static final LocalDate SIN_LIMITE_INICIO = LocalDate.of(1900, 1, 1);
    private static final LocalDate SIN_LIMITE_FIN = LocalDate.of(9999, 12, 31);

    private final TemporadaRepository temporadas;

    public TemporadaService(TemporadaRepository temporadas) {
        this.temporadas = temporadas;
    }

    /** Todas las temporadas, o las que tienen algun dia dentro de [desde, hasta]. */
    @Transactional(readOnly = true)
    public List<TemporadaDto> listar(LocalDate desde, LocalDate hasta) {
        List<Temporada> lista = desde == null && hasta == null ? temporadas.findAllByOrderByFechaInicioAsc()
                : temporadas.findSolapadas(desde == null ? SIN_LIMITE_INICIO : desde,
                        hasta == null ? SIN_LIMITE_FIN : hasta);
        return lista.stream().map(TemporadaDto::de).toList();
    }

    @Transactional(readOnly = true)
    public TemporadaDto obtener(Long id) {
        return TemporadaDto.de(buscar(id));
    }

    public TemporadaDto crear(TemporadaPeticion p) {
        comprobar(p, null);
        return TemporadaDto.de(temporadas.save(new Temporada(p.nivel(), p.fechaInicio(), p.fechaFin())));
    }

    public TemporadaDto actualizar(Long id, TemporadaPeticion p) {
        Temporada t = buscar(id);
        comprobar(p, id);
        t.setNivel(p.nivel());
        t.setFechaInicio(p.fechaInicio());
        t.setFechaFin(p.fechaFin());
        return TemporadaDto.de(t);
    }

    /** Las reservas ya hechas no cambian: guardan su precio (RF-27). */
    public void borrar(Long id) {
        temporadas.delete(buscar(id));
    }

    Temporada buscar(Long id) {
        return temporadas.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Temporada", id));
    }

    private void comprobar(TemporadaPeticion p, Long idActual) {
        if (p.fechaFin().isBefore(p.fechaInicio())) {
            throw new ReglaNegocioException("La fecha de fin no puede ser anterior a la de inicio.");
        }
        temporadas.findSolapadas(p.fechaInicio(), p.fechaFin()).stream()
                .filter(t -> !t.getId().equals(idActual))
                .findFirst()
                .ifPresent(t -> {
                    throw new ConflictoException("Se solapa con la temporada " + t.getId() + " (" + t.getNivel()
                            + ", del " + t.getFechaInicio() + " al " + t.getFechaFin() + ").");
                });
    }
}
