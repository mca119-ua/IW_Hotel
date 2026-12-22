package es.ua.iw.hotel.catalogo;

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

import es.ua.iw.hotel.catalogo.dto.SuplementoDto;
import es.ua.iw.hotel.catalogo.dto.SuplementoPeticion;
import es.ua.iw.hotel.comun.Respuestas;
import es.ua.iw.hotel.modelo.TipoEspacio;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/suplementos")
@Tag(name = "Suplementos", description = "Regímenes de habitación y servicios de sala (O-2).")
public class SuplementoController {

    private final SuplementoService servicio;

    public SuplementoController(SuplementoService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(summary = "Listar suplementos")
    public List<SuplementoDto> listar(
            @Parameter(description = "Solo los de habitación o los de sala") @RequestParam(required = false)
            TipoEspacio ambito) {
        return servicio.listar(ambito);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener un suplemento")
    @ApiResponse(responseCode = "404", description = "No existe")
    public SuplementoDto obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @PostMapping
    @Operation(summary = "Crear un suplemento")
    @ApiResponse(responseCode = "201", description = "Creado; la cabecera Location tiene su URL")
    @ApiResponse(responseCode = "409", description = "Ya existe uno con ese nombre en ese ámbito")
    public ResponseEntity<SuplementoDto> crear(@Valid @RequestBody SuplementoPeticion peticion) {
        SuplementoDto creado = servicio.crear(peticion);
        return Respuestas.creado(creado.id(), creado);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modificar un suplemento",
            description = "Las reservas ya hechas conservan el precio con el que se hicieron (RF-27).")
    @ApiResponse(responseCode = "404", description = "No existe")
    @ApiResponse(responseCode = "409", description = "Nombre duplicado, o cambio de ámbito de un suplemento ya usado")
    public SuplementoDto actualizar(@PathVariable Long id, @Valid @RequestBody SuplementoPeticion peticion) {
        return servicio.actualizar(id, peticion);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Borrar un suplemento", description = "Solo si no se ha usado en ninguna reserva.")
    @ApiResponse(responseCode = "204", description = "Borrado")
    @ApiResponse(responseCode = "404", description = "No existe")
    @ApiResponse(responseCode = "409", description = "Se ha usado en reservas")
    public ResponseEntity<Void> borrar(@PathVariable Long id) {
        servicio.borrar(id);
        return ResponseEntity.noContent().build();
    }
}
