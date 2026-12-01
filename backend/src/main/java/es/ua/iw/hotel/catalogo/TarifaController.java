package es.ua.iw.hotel.catalogo;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import es.ua.iw.hotel.catalogo.dto.TarifasDto;
import es.ua.iw.hotel.seguridad.Roles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/espacios/{espacioId}/tarifas")
@Tag(name = "Tarifas", description = "Precio de cada habitación (por noche) o sala (por hora) en cada nivel de "
        + "temporada (RF-11, O-2).")
public class TarifaController {

    private final TarifaService servicio;

    public TarifaController(TarifaService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(summary = "Tarifas de una habitación o sala")
    @ApiResponse(responseCode = "404", description = "El espacio no existe o está desactivado")
    public TarifasDto obtener(@Parameter(description = "Id de la habitación o sala") @PathVariable Long espacioId,
            Authentication auth) {
        return servicio.obtener(espacioId, Roles.esPersonal(auth));
    }

    @PutMapping
    @Operation(summary = "Cambiar las tarifas de una habitación o sala",
            description = "Sustituye las tres tarifas. Las reservas ya hechas conservan su precio (RF-27).")
    @ApiResponse(responseCode = "404", description = "El espacio no existe")
    public TarifasDto actualizar(@PathVariable Long espacioId, @Valid @RequestBody TarifasDto tarifas) {
        return servicio.actualizar(espacioId, tarifas);
    }
}
