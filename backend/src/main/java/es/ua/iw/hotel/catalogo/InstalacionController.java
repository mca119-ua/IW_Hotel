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

import es.ua.iw.hotel.catalogo.dto.InstalacionDto;
import es.ua.iw.hotel.catalogo.dto.InstalacionPeticion;
import es.ua.iw.hotel.comun.Respuestas;
import es.ua.iw.hotel.seguridad.Roles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/instalaciones")
@Tag(name = "Instalaciones", description = "Instalaciones que se muestran en el escaparate (RF-29).")
public class InstalacionController {

    private final InstalacionService servicio;

    public InstalacionController(InstalacionService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(summary = "Listar instalaciones", description = "En el orden del escaparate. Por defecto, solo las visibles.")
    public List<InstalacionDto> listar(
            @Parameter(description = "Incluir las ocultas. Solo tiene efecto con un token de recepción o webmaster.")
            @RequestParam(defaultValue = "false") boolean incluirOcultas,
            Authentication auth) {
        return servicio.listar(incluirOcultas && Roles.esPersonal(auth));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener una instalación")
    @ApiResponse(responseCode = "404", description = "No existe o está oculta")
    public InstalacionDto obtener(@PathVariable Long id, Authentication auth) {
        return servicio.obtener(id, Roles.esPersonal(auth));
    }

    @PostMapping
    @Operation(summary = "Crear una instalación")
    @ApiResponse(responseCode = "201", description = "Creada; la cabecera Location tiene su URL")
    public ResponseEntity<InstalacionDto> crear(@Valid @RequestBody InstalacionPeticion peticion) {
        InstalacionDto creada = servicio.crear(peticion);
        return Respuestas.creado(creada.id(), creada);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modificar una instalación", description = "Con activa = false se oculta sin borrarla.")
    @ApiResponse(responseCode = "404", description = "No existe")
    public InstalacionDto actualizar(@PathVariable Long id, @Valid @RequestBody InstalacionPeticion peticion) {
        return servicio.actualizar(id, peticion);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Borrar una instalación", description = "Borrado definitivo, con sus fotos.")
    @ApiResponse(responseCode = "204", description = "Borrada")
    @ApiResponse(responseCode = "404", description = "No existe")
    public ResponseEntity<Void> borrar(@PathVariable Long id) {
        servicio.borrar(id);
        return ResponseEntity.noContent().build();
    }
}
