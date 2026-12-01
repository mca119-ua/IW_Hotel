package es.ua.iw.hotel.catalogo;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import es.ua.iw.hotel.catalogo.dto.HabitacionDto;
import es.ua.iw.hotel.catalogo.dto.HabitacionPeticion;
import es.ua.iw.hotel.catalogo.dto.ResultadoBaja;
import es.ua.iw.hotel.comun.Respuestas;
import es.ua.iw.hotel.seguridad.Roles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/habitaciones")
@Tag(name = "Habitaciones", description = "Habitaciones concretas del hotel, con sus tarifas y fotos.")
public class HabitacionController {

    private final HabitacionService servicio;

    public HabitacionController(HabitacionService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(summary = "Listar habitaciones",
            description = "Por defecto solo las activas. Los filtros son opcionales y se combinan. "
                    + "Para saber cuáles están libres en unas fechas, usar /api/v1/disponibilidad/habitaciones.")
    public List<HabitacionDto> listar(
            @Parameter(description = "Id del tipo de habitación") @RequestParam(required = false) Long tipoId,
            @RequestParam(required = false) Integer planta,
            @Parameter(description = "Plazas mínimas") @RequestParam(required = false) Integer plazasMin,
            @Parameter(description = "Vistas (sin distinguir mayúsculas)", example = "Mar")
            @RequestParam(required = false) String vistas,
            @Parameter(description = "Incluir las desactivadas. Solo tiene efecto con un token de recepción o webmaster.")
            @RequestParam(defaultValue = "false") boolean incluirInactivas,
            Authentication auth) {
        return servicio.listar(new HabitacionService.Filtro(tipoId, planta, plazasMin, vistas,
                incluirInactivas && Roles.esPersonal(auth)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener una habitación",
            description = "Una habitación desactivada solo la ve el personal (token de recepción o webmaster).")
    @ApiResponse(responseCode = "404", description = "No existe o está desactivada")
    public HabitacionDto obtener(@PathVariable Long id, Authentication auth) {
        return servicio.obtener(id, Roles.esPersonal(auth));
    }

    @PostMapping
    @Operation(summary = "Crear una habitación", description = "Crea la habitación con sus tres tarifas por noche.")
    @ApiResponse(responseCode = "201", description = "Creada; la cabecera Location tiene su URL")
    @ApiResponse(responseCode = "409", description = "Ya existe una habitación con ese número")
    @ApiResponse(responseCode = "422", description = "El tipo de habitación no existe")
    public ResponseEntity<HabitacionDto> crear(@Valid @RequestBody HabitacionPeticion peticion) {
        HabitacionDto creada = servicio.crear(peticion);
        return Respuestas.creado(creada.id(), creada);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modificar una habitación",
            description = "Sustituye todos sus datos y tarifas. Las reservas ya hechas conservan su precio (RF-27).")
    @ApiResponse(responseCode = "404", description = "No existe")
    @ApiResponse(responseCode = "409", description = "Ya existe otra habitación con ese número")
    @ApiResponse(responseCode = "422", description = "El tipo de habitación no existe")
    public HabitacionDto actualizar(@PathVariable Long id, @Valid @RequestBody HabitacionPeticion peticion) {
        return servicio.actualizar(id, peticion);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Dar de baja una habitación",
            description = "Si nunca ha tenido reservas ni bloqueos se borra (204). Si los ha tenido, se desactiva "
                    + "en lugar de borrarse (200 con el resultado), según RF-28.")
    @ApiResponse(responseCode = "204", description = "Borrada")
    @ApiResponse(responseCode = "200", description = "Desactivada en lugar de borrada",
            content = @Content(schema = @Schema(implementation = ResultadoBaja.class)))
    @ApiResponse(responseCode = "404", description = "No existe")
    public ResponseEntity<ResultadoBaja> baja(@PathVariable Long id) {
        return servicio.baja(id).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }
}
