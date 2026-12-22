package es.ua.iw.hotel.catalogo;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.ua.iw.hotel.catalogo.dto.FotoDto;
import es.ua.iw.hotel.catalogo.dto.ResultadoBaja;
import es.ua.iw.hotel.catalogo.dto.SalaDto;
import es.ua.iw.hotel.catalogo.dto.SalaPeticion;
import es.ua.iw.hotel.catalogo.dto.SuplementoDto;
import es.ua.iw.hotel.catalogo.dto.TarifasDto;
import es.ua.iw.hotel.comun.ConflictoException;
import es.ua.iw.hotel.comun.OcupacionEspacios;
import es.ua.iw.hotel.comun.RecursoNoEncontradoException;
import es.ua.iw.hotel.comun.ReglaNegocioException;
import es.ua.iw.hotel.modelo.Espacio;
import es.ua.iw.hotel.modelo.Sala;
import es.ua.iw.hotel.modelo.Suplemento;
import es.ua.iw.hotel.modelo.TipoEspacio;
import es.ua.iw.hotel.repositorio.EspacioRepository;
import es.ua.iw.hotel.repositorio.SalaRepository;
import es.ua.iw.hotel.repositorio.SuplementoRepository;

@Service
@Transactional
public class SalaService {

    /** Filtros opcionales del listado de salas. Se exige todo el equipamiento indicado. */
    public record Filtro(Integer aforoMin, List<String> equipamiento, boolean incluirInactivas) {
    }

    private final SalaRepository salas;
    private final EspacioRepository espacios;
    private final SuplementoRepository suplementos;
    private final DatosEspacios datos;
    private final OcupacionEspacios ocupacion;

    public SalaService(SalaRepository salas, EspacioRepository espacios, SuplementoRepository suplementos,
            DatosEspacios datos, OcupacionEspacios ocupacion) {
        this.salas = salas;
        this.espacios = espacios;
        this.suplementos = suplementos;
        this.datos = datos;
        this.ocupacion = ocupacion;
    }

    @Transactional(readOnly = true)
    public List<SalaDto> listar(Filtro f) {
        List<Sala> lista = salas.findAllByOrderByNombreAsc().stream()
                .filter(s -> f.incluirInactivas() || s.isActiva())
                .filter(s -> f.aforoMin() == null || s.getAforo() >= f.aforoMin())
                .filter(s -> tieneEquipamiento(s, f.equipamiento()))
                .toList();
        return aDtos(lista);
    }

    @Transactional(readOnly = true)
    public SalaDto obtener(Long id, boolean verInactivas) {
        Sala s = buscar(id);
        if (!s.isActiva() && !verInactivas) {
            throw new RecursoNoEncontradoException("Sala", id);
        }
        return aDtos(List.of(s)).getFirst();
    }

    public SalaDto crear(SalaPeticion p) {
        if (salas.existsByNombreIgnoreCase(p.nombre().trim())) {
            throw new ConflictoException("Ya existe una sala llamada «" + p.nombre().trim() + "».");
        }
        Espacio e = espacios.save(new Espacio(TipoEspacio.SALA, p.activa() == null || p.activa()));
        Sala s = new Sala(e);
        aplicar(s, p);
        s = salas.save(s);
        datos.guardarTarifasDeSala(s.getId(), p.tarifas());
        return aDtos(List.of(s)).getFirst();
    }

    public SalaDto actualizar(Long id, SalaPeticion p) {
        Sala s = buscar(id);
        if (salas.existsByNombreIgnoreCaseAndIdNot(p.nombre().trim(), id)) {
            throw new ConflictoException("Ya existe una sala llamada «" + p.nombre().trim() + "».");
        }
        aplicar(s, p);
        if (p.activa() != null) {
            s.getEspacio().setActivo(p.activa());
        }
        datos.guardarTarifasDeSala(id, p.tarifas());
        return aDtos(List.of(s)).getFirst();
    }

    /** Borra la sala, o la desactiva si tiene reservas o bloqueos (RF-28). */
    public Optional<ResultadoBaja> baja(Long id) {
        Sala s = buscar(id);
        if (ocupacion.tieneReservasOBloqueos(id)) {
            s.getEspacio().setActivo(false);
            return Optional.of(new ResultadoBaja("DESACTIVADA",
                    "La sala tiene reservas o bloqueos: se ha desactivado en lugar de eliminarse."));
        }
        Espacio e = s.getEspacio();
        salas.delete(s);
        salas.flush();
        espacios.delete(e);
        return Optional.empty();
    }

    @Transactional(readOnly = true)
    public TarifasDto tarifas(Long id) {
        buscar(id);
        return datos.tarifasDeSalas(List.of(id)).getOrDefault(id, new TarifasDto(null, null, null));
    }

    /** Cambia el precio por hora de la sala en cada temporada. Las reservas hechas no cambian (RF-27). */
    public TarifasDto cambiarTarifas(Long id, TarifasDto tarifas) {
        buscar(id);
        return datos.guardarTarifasDeSala(id, tarifas);
    }

    Sala buscar(Long id) {
        return salas.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Sala", id));
    }

    private void aplicar(Sala s, SalaPeticion p) {
        s.setNombre(p.nombre().trim());
        s.setAforo(p.aforo());
        s.setDescripcion(p.descripcion());
        s.setSuperficieM2(p.superficieM2());

        s.getEquipamiento().clear();
        if (p.equipamiento() != null) {
            p.equipamiento().stream().map(String::trim).forEach(s.getEquipamiento()::add);
        }

        // Solo se pueden ofrecer servicios de ambito SALA (RF-41)
        s.getServicios().clear();
        if (p.servicioIds() != null) {
            for (Long idSuplemento : new TreeSet<>(p.servicioIds())) {
                Suplemento sup = suplementos.findById(idSuplemento).orElseThrow(
                        () -> new ReglaNegocioException("No existe el suplemento " + idSuplemento + "."));
                if (sup.getAmbito() != TipoEspacio.SALA) {
                    throw new ReglaNegocioException("El suplemento «" + sup.getNombre()
                            + "» es de habitación: una sala solo puede ofrecer servicios de sala.");
                }
                s.getServicios().add(sup);
            }
        }
    }

    public static boolean tieneEquipamiento(Sala s, List<String> pedido) {
        if (pedido == null || pedido.isEmpty()) {
            return true;
        }
        var tiene = s.getEquipamiento().stream().map(e -> e.toLowerCase(Locale.ROOT)).toList();
        return pedido.stream().map(e -> e.trim().toLowerCase(Locale.ROOT)).allMatch(tiene::contains);
    }

    public List<SalaDto> aDtos(List<Sala> lista) {
        List<Long> ids = lista.stream().map(Sala::getId).toList();
        Map<Long, TarifasDto> tarifas = datos.tarifasDeSalas(ids);
        Map<Long, List<FotoDto>> fotos = datos.fotosDeEspacios(ids);
        return lista.stream().map(s -> new SalaDto(s.getId(), s.getNombre(), s.getAforo(), s.getDescripcion(),
                s.getSuperficieM2(), s.isActiva(), s.getEquipamiento().stream().sorted().toList(),
                s.getServicios().stream().map(SuplementoDto::de).toList(),
                tarifas.get(s.getId()), fotos.getOrDefault(s.getId(), List.of()))).toList();
    }
}
