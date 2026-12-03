package es.ua.iw.hotel.catalogo;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.ua.iw.hotel.catalogo.dto.TarifasDto;
import es.ua.iw.hotel.catalogo.dto.TipoHabitacionDto;
import es.ua.iw.hotel.catalogo.dto.TipoHabitacionPeticion;
import es.ua.iw.hotel.comun.ConflictoException;
import es.ua.iw.hotel.comun.RecursoNoEncontradoException;
import es.ua.iw.hotel.modelo.TipoHabitacion;
import es.ua.iw.hotel.repositorio.HabitacionRepository;
import es.ua.iw.hotel.repositorio.TipoHabitacionRepository;

/** Tipos de habitacion con sus tarifas por temporada: el precio de una habitacion es el de su tipo. */
@Service
@Transactional
public class TipoHabitacionService {

    private final TipoHabitacionRepository tipos;
    private final HabitacionRepository habitaciones;
    private final DatosEspacios datos;

    public TipoHabitacionService(TipoHabitacionRepository tipos, HabitacionRepository habitaciones,
            DatosEspacios datos) {
        this.tipos = tipos;
        this.habitaciones = habitaciones;
        this.datos = datos;
    }

    @Transactional(readOnly = true)
    public List<TipoHabitacionDto> listar() {
        return aDtos(tipos.findAllByOrderByIdAsc());
    }

    @Transactional(readOnly = true)
    public TipoHabitacionDto obtener(Long id) {
        return aDtos(List.of(buscar(id))).getFirst();
    }

    public TipoHabitacionDto crear(TipoHabitacionPeticion p) {
        if (tipos.existsByNombreIgnoreCase(p.nombre().trim())) {
            throw new ConflictoException("Ya existe un tipo de habitación llamado «" + p.nombre().trim() + "».");
        }
        TipoHabitacion t = tipos.save(new TipoHabitacion(p.nombre().trim(), p.descripcion()));
        return TipoHabitacionDto.de(t, datos.guardarTarifasDeTipo(t.getId(), p.tarifas()));
    }

    public TipoHabitacionDto actualizar(Long id, TipoHabitacionPeticion p) {
        TipoHabitacion t = buscar(id);
        if (tipos.existsByNombreIgnoreCaseAndIdNot(p.nombre().trim(), id)) {
            throw new ConflictoException("Ya existe un tipo de habitación llamado «" + p.nombre().trim() + "».");
        }
        t.setNombre(p.nombre().trim());
        t.setDescripcion(p.descripcion());
        return TipoHabitacionDto.de(t, datos.guardarTarifasDeTipo(id, p.tarifas()));
    }

    /** Borra el tipo y sus tarifas, solo si ninguna habitacion es de ese tipo. */
    public void borrar(Long id) {
        TipoHabitacion t = buscar(id);
        if (habitaciones.existsByTipoId(id)) {
            throw new ConflictoException("El tipo tiene habitaciones asignadas: cámbialas de tipo antes de borrarlo.");
        }
        tipos.delete(t);
    }

    @Transactional(readOnly = true)
    public TarifasDto tarifas(Long id) {
        buscar(id);
        return datos.tarifasDeTipos(List.of(id)).getOrDefault(id, new TarifasDto(null, null, null));
    }

    /** Cambia el precio por noche del tipo en cada temporada. Las reservas hechas no cambian (RF-27). */
    public TarifasDto cambiarTarifas(Long id, TarifasDto tarifas) {
        buscar(id);
        return datos.guardarTarifasDeTipo(id, tarifas);
    }

    TipoHabitacion buscar(Long id) {
        return tipos.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Tipo de habitación", id));
    }

    private List<TipoHabitacionDto> aDtos(List<TipoHabitacion> lista) {
        Map<Long, TarifasDto> tarifas = datos.tarifasDeTipos(lista.stream().map(TipoHabitacion::getId).toList());
        return lista.stream().map(t -> TipoHabitacionDto.de(t, tarifas.get(t.getId()))).toList();
    }
}
