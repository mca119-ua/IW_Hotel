package es.ua.iw.hotel.catalogo;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.ua.iw.hotel.catalogo.dto.SuplementoDto;
import es.ua.iw.hotel.catalogo.dto.SuplementoPeticion;
import es.ua.iw.hotel.comun.ConflictoException;
import es.ua.iw.hotel.comun.OcupacionEspacios;
import es.ua.iw.hotel.comun.RecursoNoEncontradoException;
import es.ua.iw.hotel.modelo.Suplemento;
import es.ua.iw.hotel.modelo.TipoEspacio;
import es.ua.iw.hotel.repositorio.SuplementoRepository;

@Service
@Transactional
public class SuplementoService {

    private final SuplementoRepository suplementos;
    private final OcupacionEspacios ocupacion;

    public SuplementoService(SuplementoRepository suplementos, OcupacionEspacios ocupacion) {
        this.suplementos = suplementos;
        this.ocupacion = ocupacion;
    }

    @Transactional(readOnly = true)
    public List<SuplementoDto> listar(TipoEspacio ambito) {
        var lista = ambito == null ? suplementos.findAllByOrderByAmbitoAscIdAsc()
                : suplementos.findByAmbitoOrderByIdAsc(ambito);
        return lista.stream().map(SuplementoDto::de).toList();
    }

    @Transactional(readOnly = true)
    public SuplementoDto obtener(Long id) {
        return SuplementoDto.de(buscar(id));
    }

    public SuplementoDto crear(SuplementoPeticion p) {
        if (suplementos.existsByAmbitoAndNombreIgnoreCase(p.ambito(), p.nombre().trim())) {
            throw new ConflictoException("Ya existe el suplemento «" + p.nombre().trim() + "» para " + p.ambito() + ".");
        }
        return SuplementoDto.de(suplementos.save(new Suplemento(p.ambito(), p.nombre().trim(), dosDecimales(p.precio()), p.unidad())));
    }

    /** Cambiar el precio no altera las reservas ya hechas: guardan su precio unitario (RF-27). */
    public SuplementoDto actualizar(Long id, SuplementoPeticion p) {
        Suplemento s = buscar(id);
        if (suplementos.existsByAmbitoAndNombreIgnoreCaseAndIdNot(p.ambito(), p.nombre().trim(), id)) {
            throw new ConflictoException("Ya existe el suplemento «" + p.nombre().trim() + "» para " + p.ambito() + ".");
        }
        if (s.getAmbito() != p.ambito() && ocupacion.suplementoUsadoEnReservas(id)) {
            throw new ConflictoException("El suplemento se ha usado en reservas: no se puede cambiar su ámbito.");
        }
        s.setAmbito(p.ambito());
        s.setNombre(p.nombre().trim());
        s.setPrecio(dosDecimales(p.precio()));
        s.setUnidad(p.unidad());
        return SuplementoDto.de(s);
    }

    public void borrar(Long id) {
        Suplemento s = buscar(id);
        if (ocupacion.suplementoUsadoEnReservas(id)) {
            throw new ConflictoException("El suplemento se ha usado en reservas y no se puede borrar.");
        }
        suplementos.delete(s); // se quita tambien de las salas que lo ofrecian (ON DELETE CASCADE)
    }

    private static java.math.BigDecimal dosDecimales(java.math.BigDecimal precio) {
        return precio.setScale(2, java.math.RoundingMode.HALF_UP);
    }

    Suplemento buscar(Long id) {
        return suplementos.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Suplemento", id));
    }
}
