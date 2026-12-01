package es.ua.iw.hotel.catalogo;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.ua.iw.hotel.catalogo.dto.FotoDto;
import es.ua.iw.hotel.catalogo.dto.HabitacionDto;
import es.ua.iw.hotel.catalogo.dto.HabitacionPeticion;
import es.ua.iw.hotel.catalogo.dto.ResultadoBaja;
import es.ua.iw.hotel.catalogo.dto.TarifasDto;
import es.ua.iw.hotel.catalogo.dto.TipoHabitacionDto;
import es.ua.iw.hotel.comun.ConflictoException;
import es.ua.iw.hotel.comun.OcupacionEspacios;
import es.ua.iw.hotel.comun.RecursoNoEncontradoException;
import es.ua.iw.hotel.comun.ReglaNegocioException;
import es.ua.iw.hotel.modelo.Espacio;
import es.ua.iw.hotel.modelo.Habitacion;
import es.ua.iw.hotel.modelo.TipoEspacio;
import es.ua.iw.hotel.modelo.TipoHabitacion;
import es.ua.iw.hotel.repositorio.EspacioRepository;
import es.ua.iw.hotel.repositorio.HabitacionRepository;
import es.ua.iw.hotel.repositorio.TipoHabitacionRepository;

@Service
@Transactional
public class HabitacionService {

    /** Filtros opcionales del listado de habitaciones. */
    public record Filtro(Long tipoId, Integer planta, Integer plazasMin, String vistas, boolean incluirInactivas) {
    }

    private final HabitacionRepository habitaciones;
    private final EspacioRepository espacios;
    private final TipoHabitacionRepository tipos;
    private final DatosEspacios datos;
    private final OcupacionEspacios ocupacion;

    public HabitacionService(HabitacionRepository habitaciones, EspacioRepository espacios,
            TipoHabitacionRepository tipos, DatosEspacios datos, OcupacionEspacios ocupacion) {
        this.habitaciones = habitaciones;
        this.espacios = espacios;
        this.tipos = tipos;
        this.datos = datos;
        this.ocupacion = ocupacion;
    }

    @Transactional(readOnly = true)
    public List<HabitacionDto> listar(Filtro f) {
        List<Habitacion> lista = habitaciones.findAllByOrderByNumeroAsc().stream()
                .filter(h -> f.incluirInactivas() || h.isActiva())
                .filter(h -> f.tipoId() == null || h.getTipo().getId().equals(f.tipoId()))
                .filter(h -> f.planta() == null || h.getPlanta() == f.planta())
                .filter(h -> f.plazasMin() == null || h.getPlazas() >= f.plazasMin())
                .filter(h -> f.vistas() == null || f.vistas().equalsIgnoreCase(h.getVistas()))
                .toList();
        return aDtos(lista);
    }

    @Transactional(readOnly = true)
    public HabitacionDto obtener(Long id, boolean verInactivas) {
        Habitacion h = buscar(id);
        if (!h.isActiva() && !verInactivas) {
            throw new RecursoNoEncontradoException("Habitación", id);
        }
        return aDtos(List.of(h)).getFirst();
    }

    public HabitacionDto crear(HabitacionPeticion p) {
        if (habitaciones.existsByNumero(p.numero())) {
            throw new ConflictoException("Ya existe la habitación número " + p.numero() + ".");
        }
        Espacio e = espacios.save(new Espacio(TipoEspacio.HABITACION, p.activa() == null || p.activa()));
        Habitacion h = new Habitacion(e);
        aplicar(h, p);
        h = habitaciones.save(h);
        datos.guardarTarifas(h.getId(), p.tarifas());
        return aDtos(List.of(h)).getFirst();
    }

    public HabitacionDto actualizar(Long id, HabitacionPeticion p) {
        Habitacion h = buscar(id);
        if (habitaciones.existsByNumeroAndIdNot(p.numero(), id)) {
            throw new ConflictoException("Ya existe la habitación número " + p.numero() + ".");
        }
        aplicar(h, p);
        if (p.activa() != null) {
            h.getEspacio().setActivo(p.activa());
        }
        datos.guardarTarifas(id, p.tarifas());
        return aDtos(List.of(h)).getFirst();
    }

    /**
     * Borra la habitacion, o la desactiva si tiene reservas o bloqueos (RF-28).
     * Devuelve el resultado solo cuando se desactiva.
     */
    public Optional<ResultadoBaja> baja(Long id) {
        Habitacion h = buscar(id);
        if (ocupacion.tieneReservasOBloqueos(id)) {
            h.getEspacio().setActivo(false);
            return Optional.of(new ResultadoBaja("DESACTIVADA",
                    "La habitación tiene reservas o bloqueos: se ha desactivado en lugar de eliminarse."));
        }
        Espacio e = h.getEspacio();
        habitaciones.delete(h);
        habitaciones.flush();
        espacios.delete(e); // las tarifas y fotos se borran en cascada en la BD
        return Optional.empty();
    }

    Habitacion buscar(Long id) {
        return habitaciones.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Habitación", id));
    }

    private void aplicar(Habitacion h, HabitacionPeticion p) {
        TipoHabitacion tipo = tipos.findById(p.tipoId())
                .orElseThrow(() -> new ReglaNegocioException("No existe el tipo de habitación " + p.tipoId() + "."));
        h.setNumero(p.numero());
        h.setPlanta(p.planta());
        h.setTipo(tipo);
        h.setPlazas(p.plazas());
        h.setVistas(p.vistas());
        h.setSuperficieM2(p.superficieM2());
    }

    private List<HabitacionDto> aDtos(List<Habitacion> lista) {
        List<Long> ids = lista.stream().map(Habitacion::getId).toList();
        Map<Long, TarifasDto> tarifas = datos.tarifas(ids);
        Map<Long, List<FotoDto>> fotos = datos.fotosDeEspacios(ids);
        return lista.stream().map(h -> new HabitacionDto(h.getId(), h.getNumero(), h.getPlanta(),
                TipoHabitacionDto.de(h.getTipo()), h.getPlazas(), h.getVistas(), h.getSuperficieM2(), h.isActiva(),
                tarifas.get(h.getId()), fotos.getOrDefault(h.getId(), List.of()))).toList();
    }
}
