package es.ua.iw.hotel.catalogo;

import java.time.LocalDate;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import es.ua.iw.hotel.catalogo.dto.TemporadaDto;
import es.ua.iw.hotel.catalogo.dto.TemporadaPeticion;
import es.ua.iw.hotel.comun.Respuestas;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/temporadas")
@Tag(name = "Temporadas", description = "Periodos de temporada baja, media y alta. El precio de cada noche u hora "
        + "es la tarifa del nivel de su fecha (RF-16).")
public class TemporadaController {

    private final TemporadaService servicio;

    public TemporadaController(TemporadaService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(summary = "Listar temporadas", description = "Ordenadas por fecha. Con desde/hasta, solo las que "
            + "tienen algún día en ese rango.")
    public List<TemporadaDto> listar(
            @Parameter(example = "2027-01-01") @RequestParam(required = false) LocalDate desde,
            @Parameter(example = "2027-12-31") @RequestParam(required = false) LocalDate hasta) {
        return servicio.listar(desde, hasta);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener una temporada")
    @ApiResponse(responseCode = "404", description = "No existe")
    public TemporadaDto obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @PostMapping
    @Operation(summary = "Crear una temporada")
    @ApiResponse(responseCode = "201", description = "Creada; la cabecera Location tiene su URL")
    @ApiResponse(responseCode = "409", description = "Se solapa con otra temporada")
    @ApiResponse(responseCode = "422", description = "La fecha de fin es anterior a la de inicio")
    public ResponseEntity<TemporadaDto> crear(@Valid @RequestBody TemporadaPeticion peticion) {
        TemporadaDto creada = servicio.crear(peticion);
        return Respuestas.creado(creada.id(), creada);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modificar una temporada")
    @ApiResponse(responseCode = "404", description = "No existe")
    @ApiResponse(responseCode = "409", description = "Se solapa con otra temporada")
    @ApiResponse(responseCode = "422", description = "La fecha de fin es anterior a la de inicio")
    public TemporadaDto actualizar(@PathVariable Long id, @Valid @RequestBody TemporadaPeticion peticion) {
        return servicio.actualizar(id, peticion);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Borrar una temporada",
            description = "Las fechas que cubría quedan sin precio hasta que otra temporada las cubra.")
    @ApiResponse(responseCode = "204", description = "Borrada")
    @ApiResponse(responseCode = "404", description = "No existe")
    public ResponseEntity<Void> borrar(@PathVariable Long id) {
        servicio.borrar(id);
        return ResponseEntity.noContent().build();
    }
}
