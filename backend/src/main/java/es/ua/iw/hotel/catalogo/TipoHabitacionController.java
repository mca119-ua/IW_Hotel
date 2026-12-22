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
import org.springframework.web.bind.annotation.RestController;

import es.ua.iw.hotel.catalogo.dto.TarifasDto;
import es.ua.iw.hotel.catalogo.dto.TipoHabitacionDto;
import es.ua.iw.hotel.catalogo.dto.TipoHabitacionPeticion;
import es.ua.iw.hotel.comun.Respuestas;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/tipos-habitacion")
@Tag(name = "Tipos de habitación", description = "Lo que reserva el cliente: el número concreto se asigna al "
        + "reservar. El precio por noche depende del tipo y de la temporada.")
public class TipoHabitacionController {

    private final TipoHabitacionService servicio;

    public TipoHabitacionController(TipoHabitacionService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(summary = "Listar los tipos de habitación")
    public List<TipoHabitacionDto> listar() {
        return servicio.listar();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener un tipo de habitación")
    @ApiResponse(responseCode = "404", description = "No existe")
    public TipoHabitacionDto obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @PostMapping
    @Operation(summary = "Crear un tipo de habitación", description = "Con su precio por noche en cada temporada.")
    @ApiResponse(responseCode = "201", description = "Creado; la cabecera Location tiene su URL")
    @ApiResponse(responseCode = "409", description = "Ya existe un tipo con ese nombre")
    public ResponseEntity<TipoHabitacionDto> crear(@Valid @RequestBody TipoHabitacionPeticion peticion) {
        TipoHabitacionDto creado = servicio.crear(peticion);
        return Respuestas.creado(creado.id(), creado);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modificar un tipo de habitación",
            description = "Sustituye sus datos y tarifas. Las reservas hechas conservan su precio (RF-27).")
    @ApiResponse(responseCode = "404", description = "No existe")
    @ApiResponse(responseCode = "409", description = "Ya existe otro tipo con ese nombre")
    public TipoHabitacionDto actualizar(@PathVariable Long id, @Valid @RequestBody TipoHabitacionPeticion peticion) {
        return servicio.actualizar(id, peticion);
    }

    @GetMapping("/{id}/tarifas")
    @Operation(summary = "Tarifas de un tipo de habitación", description = "Precio por noche en cada temporada.")
    @ApiResponse(responseCode = "404", description = "No existe")
    public TarifasDto tarifas(@PathVariable Long id) {
        return servicio.tarifas(id);
    }

    @PutMapping("/{id}/tarifas")
    @Operation(summary = "Cambiar las tarifas de un tipo de habitación",
            description = "Sustituye el precio por noche de las tres temporadas. Afecta a todas las habitaciones del "
                    + "tipo; las reservas ya hechas conservan su precio (RF-27).")
    @ApiResponse(responseCode = "404", description = "No existe")
    public TarifasDto cambiarTarifas(@PathVariable Long id, @Valid @RequestBody TarifasDto tarifas) {
        return servicio.cambiarTarifas(id, tarifas);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Borrar un tipo de habitación",
            description = "Borra también sus tarifas. Solo si ninguna habitación es de ese tipo.")
    @ApiResponse(responseCode = "204", description = "Borrado")
    @ApiResponse(responseCode = "404", description = "No existe")
    @ApiResponse(responseCode = "409", description = "Hay habitaciones de ese tipo")
    public ResponseEntity<Void> borrar(@PathVariable Long id) {
        servicio.borrar(id);
        return ResponseEntity.noContent().build();
    }
}
