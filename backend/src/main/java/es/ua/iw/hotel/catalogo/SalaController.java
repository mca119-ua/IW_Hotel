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

import es.ua.iw.hotel.catalogo.dto.ResultadoBaja;
import es.ua.iw.hotel.catalogo.dto.SalaDto;
import es.ua.iw.hotel.catalogo.dto.SalaPeticion;
import es.ua.iw.hotel.catalogo.dto.TarifasDto;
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
@RequestMapping("/api/v1/salas")
@Tag(name = "Salas", description = "Salas de conferencias con su aforo, equipamiento, servicios, tarifas y fotos.")
public class SalaController {

    private final SalaService servicio;

    public SalaController(SalaService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(summary = "Listar salas",
            description = "Por defecto solo las activas. Para saber cuáles están libres en una fecha, usar "
                    + "/api/v1/disponibilidad/salas.")
    public List<SalaDto> listar(
            @Parameter(description = "Aforo mínimo") @RequestParam(required = false) Integer aforoMin,
            @Parameter(description = "Equipamiento exigido; se puede repetir y debe tenerlo todo.",
                    example = "Proyector") @RequestParam(required = false) List<String> equipamiento,
            @Parameter(description = "Incluir las desactivadas. Solo tiene efecto con un token de recepción o webmaster.")
            @RequestParam(defaultValue = "false") boolean incluirInactivas,
            Authentication auth) {
        return servicio.listar(new SalaService.Filtro(aforoMin, equipamiento,
                incluirInactivas && Roles.esPersonal(auth)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener una sala",
            description = "Una sala desactivada solo la ve el personal (token de recepción o webmaster).")
    @ApiResponse(responseCode = "404", description = "No existe o está desactivada")
    public SalaDto obtener(@PathVariable Long id, Authentication auth) {
        return servicio.obtener(id, Roles.esPersonal(auth));
    }

    @PostMapping
    @Operation(summary = "Crear una sala", description = "Crea la sala con su equipamiento, servicios y tarifas por hora.")
    @ApiResponse(responseCode = "201", description = "Creada; la cabecera Location tiene su URL")
    @ApiResponse(responseCode = "409", description = "Ya existe una sala con ese nombre")
    @ApiResponse(responseCode = "422", description = "Algún servicio no existe o no es de ámbito SALA")
    public ResponseEntity<SalaDto> crear(@Valid @RequestBody SalaPeticion peticion) {
        SalaDto creada = servicio.crear(peticion);
        return Respuestas.creado(creada.id(), creada);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modificar una sala",
            description = "Sustituye todos sus datos, equipamiento, servicios y tarifas.")
    @ApiResponse(responseCode = "404", description = "No existe")
    @ApiResponse(responseCode = "409", description = "Ya existe otra sala con ese nombre")
    @ApiResponse(responseCode = "422", description = "Algún servicio no existe o no es de ámbito SALA")
    public SalaDto actualizar(@PathVariable Long id, @Valid @RequestBody SalaPeticion peticion) {
        return servicio.actualizar(id, peticion);
    }

    @GetMapping("/{id}/tarifas")
    @Operation(summary = "Tarifas de una sala", description = "Precio por hora en cada temporada.")
    @ApiResponse(responseCode = "404", description = "No existe o está desactivada")
    public TarifasDto tarifas(@PathVariable Long id, Authentication auth) {
        servicio.obtener(id, Roles.esPersonal(auth)); // 404 si no existe o, para el publico, si esta desactivada
        return servicio.tarifas(id);
    }

    @PutMapping("/{id}/tarifas")
    @Operation(summary = "Cambiar las tarifas de una sala",
            description = "Sustituye el precio por hora de las tres temporadas. Las reservas ya hechas conservan su "
                    + "precio (RF-27).")
    @ApiResponse(responseCode = "404", description = "No existe")
    public TarifasDto cambiarTarifas(@PathVariable Long id, @Valid @RequestBody TarifasDto tarifas) {
        return servicio.cambiarTarifas(id, tarifas);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Dar de baja una sala",
            description = "Si nunca ha tenido reservas ni bloqueos se borra (204); si los ha tenido, se desactiva (200).")
    @ApiResponse(responseCode = "204", description = "Borrada")
    @ApiResponse(responseCode = "200", description = "Desactivada en lugar de borrada",
            content = @Content(schema = @Schema(implementation = ResultadoBaja.class)))
    @ApiResponse(responseCode = "404", description = "No existe")
    public ResponseEntity<ResultadoBaja> baja(@PathVariable Long id) {
        return servicio.baja(id).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }
}
