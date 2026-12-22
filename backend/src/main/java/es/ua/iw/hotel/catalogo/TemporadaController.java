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

import es.ua.iw.hotel.catalogo.dto.PeriodoTemporadaDto;
import es.ua.iw.hotel.catalogo.dto.PeriodoTemporadaPeticion;
import es.ua.iw.hotel.catalogo.dto.TemporadaDto;
import es.ua.iw.hotel.comun.Respuestas;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/temporadas")
@Tag(name = "Temporadas", description = "Temporadas baja, media y alta, y los periodos de fechas de cada una. El precio "
        + "de cada noche u hora es la tarifa de la temporada de su fecha (RF-16).")
public class TemporadaController {

    private final TemporadaService servicio;

    public TemporadaController(TemporadaService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(summary = "Listar las temporadas", description = "Las tres temporadas con sus periodos de fechas.")
    public List<TemporadaDto> listar() {
        return servicio.listar();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener una temporada", description = "Con sus periodos de fechas.")
    @ApiResponse(responseCode = "404", description = "No existe")
    public TemporadaDto obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @GetMapping("/periodos")
    @Operation(summary = "Listar los periodos de temporada",
            description = "Ordenados por fecha. Con desde/hasta, solo los que tienen algún día en ese rango.")
    public List<PeriodoTemporadaDto> listarPeriodos(
            @Parameter(example = "2027-01-01") @RequestParam(required = false) LocalDate desde,
            @Parameter(example = "2027-12-31") @RequestParam(required = false) LocalDate hasta) {
        return servicio.listarPeriodos(desde, hasta);
    }

    @GetMapping("/periodos/{id}")
    @Operation(summary = "Obtener un periodo de temporada")
    @ApiResponse(responseCode = "404", description = "No existe")
    public PeriodoTemporadaDto obtenerPeriodo(@PathVariable Long id) {
        return servicio.obtenerPeriodo(id);
    }

    @PostMapping("/periodos")
    @Operation(summary = "Crear un periodo de temporada")
    @ApiResponse(responseCode = "201", description = "Creado; la cabecera Location tiene su URL")
    @ApiResponse(responseCode = "409", description = "Se solapa con otro periodo")
    @ApiResponse(responseCode = "422", description = "La fecha de fin es anterior a la de inicio")
    public ResponseEntity<PeriodoTemporadaDto> crearPeriodo(@Valid @RequestBody PeriodoTemporadaPeticion peticion) {
        PeriodoTemporadaDto creado = servicio.crearPeriodo(peticion);
        return Respuestas.creado(creado.id(), creado);
    }

    @PutMapping("/periodos/{id}")
    @Operation(summary = "Modificar un periodo de temporada")
    @ApiResponse(responseCode = "404", description = "No existe")
    @ApiResponse(responseCode = "409", description = "Se solapa con otro periodo")
    @ApiResponse(responseCode = "422", description = "La fecha de fin es anterior a la de inicio")
    public PeriodoTemporadaDto actualizarPeriodo(@PathVariable Long id,
            @Valid @RequestBody PeriodoTemporadaPeticion peticion) {
        return servicio.actualizarPeriodo(id, peticion);
    }

    @DeleteMapping("/periodos/{id}")
    @Operation(summary = "Borrar un periodo de temporada",
            description = "Las fechas que cubría quedan sin precio hasta que otro periodo las cubra.")
    @ApiResponse(responseCode = "204", description = "Borrado")
    @ApiResponse(responseCode = "404", description = "No existe")
    public ResponseEntity<Void> borrarPeriodo(@PathVariable Long id) {
        servicio.borrarPeriodo(id);
        return ResponseEntity.noContent().build();
    }
}
