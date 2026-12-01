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
import org.springframework.web.bind.annotation.RestController;

import es.ua.iw.hotel.catalogo.dto.FotoDto;
import es.ua.iw.hotel.catalogo.dto.FotoPeticion;
import es.ua.iw.hotel.comun.Respuestas;
import es.ua.iw.hotel.seguridad.Roles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Fotos", description = "Fotos de habitaciones, salas e instalaciones (O-1). Se guarda la URL de la imagen.")
public class FotoController {

    private final FotoService servicio;

    public FotoController(FotoService servicio) {
        this.servicio = servicio;
    }

    @GetMapping("/espacios/{espacioId}/fotos")
    @Operation(summary = "Fotos de una habitación o sala", description = "En orden de galería.")
    @ApiResponse(responseCode = "404", description = "El espacio no existe o está desactivado")
    public List<FotoDto> deEspacio(
            @Parameter(description = "Id de la habitación o sala") @PathVariable Long espacioId, Authentication auth) {
        return servicio.deEspacio(espacioId, Roles.esPersonal(auth));
    }

    @PostMapping("/espacios/{espacioId}/fotos")
    @Operation(summary = "Añadir una foto a una habitación o sala")
    @ApiResponse(responseCode = "201", description = "Añadida; la cabecera Location tiene su URL")
    @ApiResponse(responseCode = "404", description = "El espacio no existe")
    public ResponseEntity<FotoDto> agregarAEspacio(@PathVariable Long espacioId,
            @Valid @RequestBody FotoPeticion peticion) {
        FotoDto foto = servicio.agregarAEspacio(espacioId, peticion);
        return Respuestas.creadoEn("/api/v1/fotos/{id}", foto.id(), foto);
    }

    @GetMapping("/instalaciones/{instalacionId}/fotos")
    @Operation(summary = "Fotos de una instalación", description = "En orden de galería.")
    @ApiResponse(responseCode = "404", description = "La instalación no existe o está oculta")
    public List<FotoDto> deInstalacion(@PathVariable Long instalacionId, Authentication auth) {
        return servicio.deInstalacion(instalacionId, Roles.esPersonal(auth));
    }

    @PostMapping("/instalaciones/{instalacionId}/fotos")
    @Operation(summary = "Añadir una foto a una instalación")
    @ApiResponse(responseCode = "201", description = "Añadida; la cabecera Location tiene su URL")
    @ApiResponse(responseCode = "404", description = "La instalación no existe")
    public ResponseEntity<FotoDto> agregarAInstalacion(@PathVariable Long instalacionId,
            @Valid @RequestBody FotoPeticion peticion) {
        FotoDto foto = servicio.agregarAInstalacion(instalacionId, peticion);
        return Respuestas.creadoEn("/api/v1/fotos/{id}", foto.id(), foto);
    }

    @PutMapping("/fotos/{id}")
    @Operation(summary = "Modificar una foto", description = "Cambia su URL, su orden o si es la principal.")
    @ApiResponse(responseCode = "404", description = "No existe")
    public FotoDto actualizar(@PathVariable Long id, @Valid @RequestBody FotoPeticion peticion) {
        return servicio.actualizar(id, peticion);
    }

    @DeleteMapping("/fotos/{id}")
    @Operation(summary = "Borrar una foto")
    @ApiResponse(responseCode = "204", description = "Borrada")
    @ApiResponse(responseCode = "404", description = "No existe")
    public ResponseEntity<Void> borrar(@PathVariable Long id) {
        servicio.borrar(id);
        return ResponseEntity.noContent().build();
    }
}
