package es.ua.iw.hotel.catalogo;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import es.ua.iw.hotel.catalogo.dto.TarifaDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/tarifas")
@Tag(name = "Tarifas", description = "Precio de cada tipo de habitación (por noche) y de cada sala (por hora) en cada "
        + "temporada (RF-11, RF-16). Se cambian en /tipos-habitacion/{id}/tarifas y /salas/{id}/tarifas.")
public class TarifaController {

    private final TarifaService servicio;

    public TarifaController(TarifaService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(summary = "Listar todas las tarifas",
            description = "Una fila por tipo de habitación o sala y temporada.")
    public List<TarifaDto> listar() {
        return servicio.listar();
    }
}
