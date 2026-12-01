package es.ua.iw.hotel.catalogo;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.ua.iw.hotel.catalogo.dto.TipoHabitacionDto;
import es.ua.iw.hotel.catalogo.dto.TipoHabitacionPeticion;
import es.ua.iw.hotel.comun.ConflictoException;
import es.ua.iw.hotel.comun.RecursoNoEncontradoException;
import es.ua.iw.hotel.modelo.TipoHabitacion;
import es.ua.iw.hotel.repositorio.HabitacionRepository;
import es.ua.iw.hotel.repositorio.TipoHabitacionRepository;

@Service
@Transactional
public class TipoHabitacionService {

    private final TipoHabitacionRepository tipos;
    private final HabitacionRepository habitaciones;

    public TipoHabitacionService(TipoHabitacionRepository tipos, HabitacionRepository habitaciones) {
        this.tipos = tipos;
        this.habitaciones = habitaciones;
    }

    @Transactional(readOnly = true)
    public List<TipoHabitacionDto> listar() {
        return tipos.findAllByOrderByIdAsc().stream().map(TipoHabitacionDto::de).toList();
    }

    @Transactional(readOnly = true)
    public TipoHabitacionDto obtener(Long id) {
        return TipoHabitacionDto.de(buscar(id));
    }

    public TipoHabitacionDto crear(TipoHabitacionPeticion p) {
        if (tipos.existsByNombreIgnoreCase(p.nombre().trim())) {
            throw new ConflictoException("Ya existe un tipo de habitación llamado «" + p.nombre().trim() + "».");
        }
        return TipoHabitacionDto.de(tipos.save(new TipoHabitacion(p.nombre().trim(), p.descripcion())));
    }

    public TipoHabitacionDto actualizar(Long id, TipoHabitacionPeticion p) {
        TipoHabitacion t = buscar(id);
        if (tipos.existsByNombreIgnoreCaseAndIdNot(p.nombre().trim(), id)) {
            throw new ConflictoException("Ya existe un tipo de habitación llamado «" + p.nombre().trim() + "».");
        }
        t.setNombre(p.nombre().trim());
        t.setDescripcion(p.descripcion());
        return TipoHabitacionDto.de(t);
    }

    public void borrar(Long id) {
        TipoHabitacion t = buscar(id);
        if (habitaciones.existsByTipoId(id)) {
            throw new ConflictoException("El tipo tiene habitaciones asignadas: cámbialas de tipo antes de borrarlo.");
        }
        tipos.delete(t);
    }

    TipoHabitacion buscar(Long id) {
        return tipos.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Tipo de habitación", id));
    }
}
