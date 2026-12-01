package es.ua.iw.hotel.catalogo;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.ua.iw.hotel.catalogo.dto.FotoDto;
import es.ua.iw.hotel.catalogo.dto.InstalacionDto;
import es.ua.iw.hotel.catalogo.dto.InstalacionPeticion;
import es.ua.iw.hotel.comun.RecursoNoEncontradoException;
import es.ua.iw.hotel.modelo.AccesoInstalacion;
import es.ua.iw.hotel.modelo.Instalacion;
import es.ua.iw.hotel.repositorio.InstalacionRepository;

@Service
@Transactional
public class InstalacionService {

    private final InstalacionRepository instalaciones;
    private final DatosEspacios datos;

    public InstalacionService(InstalacionRepository instalaciones, DatosEspacios datos) {
        this.instalaciones = instalaciones;
        this.datos = datos;
    }

    @Transactional(readOnly = true)
    public List<InstalacionDto> listar(boolean incluirOcultas) {
        return aDtos(instalaciones.findAllByOrderByOrdenAscIdAsc().stream()
                .filter(i -> incluirOcultas || i.isActiva())
                .toList());
    }

    @Transactional(readOnly = true)
    public InstalacionDto obtener(Long id, boolean verOcultas) {
        Instalacion i = buscar(id);
        if (!i.isActiva() && !verOcultas) {
            throw new RecursoNoEncontradoException("Instalación", id);
        }
        return aDtos(List.of(i)).getFirst();
    }

    public InstalacionDto crear(InstalacionPeticion p) {
        Instalacion i = new Instalacion();
        aplicar(i, p);
        return aDtos(List.of(instalaciones.save(i))).getFirst();
    }

    public InstalacionDto actualizar(Long id, InstalacionPeticion p) {
        Instalacion i = buscar(id);
        aplicar(i, p);
        return aDtos(List.of(i)).getFirst();
    }

    /** Borrado definitivo (con sus fotos). Para ocultarla sin borrarla, actualizarla con activa = false. */
    public void borrar(Long id) {
        instalaciones.delete(buscar(id));
    }

    Instalacion buscar(Long id) {
        return instalaciones.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Instalación", id));
    }

    private static void aplicar(Instalacion i, InstalacionPeticion p) {
        i.setNombre(p.nombre().trim());
        i.setDescripcion(p.descripcion());
        i.setHorario(p.horario());
        i.setAcceso(p.acceso() == null ? AccesoInstalacion.PUBLICO : p.acceso());
        i.setOrden(p.orden() == null ? 0 : p.orden());
        i.setActiva(p.activa() == null || p.activa());
    }

    private List<InstalacionDto> aDtos(List<Instalacion> lista) {
        Map<Long, List<FotoDto>> fotos = datos.fotosDeInstalaciones(lista.stream().map(Instalacion::getId).toList());
        return lista.stream().map(i -> new InstalacionDto(i.getId(), i.getNombre(), i.getDescripcion(),
                i.getHorario(), i.getAcceso(), i.getOrden(), i.isActiva(), fotos.getOrDefault(i.getId(), List.of())))
                .toList();
    }
}
