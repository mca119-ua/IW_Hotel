package es.ua.iw.hotel.catalogo;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.ua.iw.hotel.catalogo.dto.TarifasDto;
import es.ua.iw.hotel.comun.RecursoNoEncontradoException;
import es.ua.iw.hotel.modelo.Espacio;
import es.ua.iw.hotel.repositorio.EspacioRepository;

/** Tarifas de un espacio por nivel de temporada (RF-11, O-2). */
@Service
@Transactional
public class TarifaService {

    private final EspacioRepository espacios;
    private final DatosEspacios datos;

    public TarifaService(EspacioRepository espacios, DatosEspacios datos) {
        this.espacios = espacios;
        this.datos = datos;
    }

    @Transactional(readOnly = true)
    public TarifasDto obtener(Long espacioId, boolean verInactivos) {
        Espacio e = espacios.findById(espacioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Espacio", espacioId));
        if (!e.isActivo() && !verInactivos) {
            throw new RecursoNoEncontradoException("Espacio", espacioId);
        }
        TarifasDto t = datos.tarifas(List.of(espacioId)).get(espacioId);
        return t == null ? new TarifasDto(null, null, null) : t;
    }

    public TarifasDto actualizar(Long espacioId, TarifasDto nuevas) {
        if (!espacios.existsById(espacioId)) {
            throw new RecursoNoEncontradoException("Espacio", espacioId);
        }
        return datos.guardarTarifas(espacioId, nuevas);
    }
}
