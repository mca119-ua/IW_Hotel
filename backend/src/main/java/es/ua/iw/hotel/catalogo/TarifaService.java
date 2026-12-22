package es.ua.iw.hotel.catalogo;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.ua.iw.hotel.catalogo.dto.TarifaDto;
import es.ua.iw.hotel.repositorio.TarifaRepository;

/**
 * Consulta de todas las tarifas: tipo de habitacion (o sala) x temporada. Se cambian desde el tipo
 * de habitacion o la sala (PUT /tipos-habitacion/{id}/tarifas y /salas/{id}/tarifas).
 */
@Service
@Transactional(readOnly = true)
public class TarifaService {

    private final TarifaRepository tarifas;

    public TarifaService(TarifaRepository tarifas) {
        this.tarifas = tarifas;
    }

    public List<TarifaDto> listar() {
        return tarifas.findAllByOrderByIdAsc().stream().map(TarifaDto::de).toList();
    }
}
