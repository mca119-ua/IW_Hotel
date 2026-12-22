package es.ua.iw.hotel.catalogo;

import java.time.Duration;
import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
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
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import es.ua.iw.hotel.catalogo.dto.FotoDto;
import es.ua.iw.hotel.catalogo.dto.FotoPeticion;
import es.ua.iw.hotel.comun.Respuestas;
import es.ua.iw.hotel.seguridad.Roles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.PositiveOrZero;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Fotos", description = "Fotos de habitaciones, salas e instalaciones (O-1). Se suben como fichero "
        + "(JPEG, PNG o WebP, máximo 5 MB) y se sirven en /api/v1/fotos/{id}/imagen.")
public class FotoController {

    private static final String SUBIDA = "Fichero de imagen JPEG, PNG o WebP de hasta 5 MB. El tipo se comprueba por "
            + "el contenido del fichero, no por su extensión.";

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

    @PostMapping(path = "/espacios/{espacioId}/fotos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Subir una foto de una habitación o sala",
            description = "Petición multipart/form-data con el fichero en el campo «fichero». " + SUBIDA)
    @ApiResponse(responseCode = "201", description = "Subida; la cabecera Location tiene la URL de la foto")
    @ApiResponse(responseCode = "404", description = "El espacio no existe")
    @ApiResponse(responseCode = "413", description = "El fichero supera los 5 MB")
    @ApiResponse(responseCode = "415", description = "El fichero no es una imagen JPEG, PNG o WebP, o está vacío")
    public ResponseEntity<FotoDto> subirAEspacio(@PathVariable Long espacioId,
            @Parameter(description = SUBIDA) @RequestPart("fichero") MultipartFile fichero,
            @Parameter(description = "Posición en la galería; por defecto 0") @RequestParam(required = false)
            @PositiveOrZero Integer orden,
            @Parameter(description = "Si es la foto principal; las demás dejan de serlo")
            @RequestParam(required = false) Boolean principal) {
        FotoDto foto = servicio.subirAEspacio(espacioId, fichero, new FotoPeticion(orden, principal));
        return Respuestas.creadoEn("/api/v1/fotos/{id}", foto.id(), foto);
    }

    @GetMapping("/instalaciones/{instalacionId}/fotos")
    @Operation(summary = "Fotos de una instalación", description = "En orden de galería.")
    @ApiResponse(responseCode = "404", description = "La instalación no existe o está oculta")
    public List<FotoDto> deInstalacion(@PathVariable Long instalacionId, Authentication auth) {
        return servicio.deInstalacion(instalacionId, Roles.esPersonal(auth));
    }

    @PostMapping(path = "/instalaciones/{instalacionId}/fotos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Subir una foto de una instalación",
            description = "Petición multipart/form-data con el fichero en el campo «fichero». " + SUBIDA)
    @ApiResponse(responseCode = "201", description = "Subida; la cabecera Location tiene la URL de la foto")
    @ApiResponse(responseCode = "404", description = "La instalación no existe")
    @ApiResponse(responseCode = "413", description = "El fichero supera los 5 MB")
    @ApiResponse(responseCode = "415", description = "El fichero no es una imagen JPEG, PNG o WebP, o está vacío")
    public ResponseEntity<FotoDto> subirAInstalacion(@PathVariable Long instalacionId,
            @Parameter(description = SUBIDA) @RequestPart("fichero") MultipartFile fichero,
            @Parameter(description = "Posición en la galería; por defecto 0") @RequestParam(required = false)
            @PositiveOrZero Integer orden,
            @Parameter(description = "Si es la foto principal; las demás dejan de serlo")
            @RequestParam(required = false) Boolean principal) {
        FotoDto foto = servicio.subirAInstalacion(instalacionId, fichero, new FotoPeticion(orden, principal));
        return Respuestas.creadoEn("/api/v1/fotos/{id}", foto.id(), foto);
    }

    @GetMapping("/fotos/{id}/imagen")
    @Operation(summary = "Imagen de una foto",
            description = "Devuelve el fichero de una foto subida, con su tipo (image/jpeg, image/png o image/webp). "
                    + "Es la URL que aparece en el campo «url» de las fotos. Se puede usar directamente en <img src>.")
    @ApiResponse(responseCode = "200", description = "La imagen",
            content = @Content(mediaType = "image/*", schema = @Schema(type = "string", format = "binary")))
    @ApiResponse(responseCode = "404", description = "La foto no existe o no es un fichero subido")
    public ResponseEntity<byte[]> imagen(@PathVariable Long id) {
        FotoService.Imagen imagen = servicio.imagen(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(imagen.tipoMime()))
                .contentLength(imagen.datos().length)
                .cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePublic())
                .body(imagen.datos());
    }

    @PutMapping("/fotos/{id}")
    @Operation(summary = "Cambiar el orden de una foto o si es la principal",
            description = "La imagen no se cambia: para sustituirla, borrar la foto y subir otra.")
    @ApiResponse(responseCode = "404", description = "No existe")
    public FotoDto actualizar(@PathVariable Long id, @Valid @RequestBody FotoPeticion peticion) {
        return servicio.actualizar(id, peticion);
    }

    @DeleteMapping("/fotos/{id}")
    @Operation(summary = "Borrar una foto", description = "Borra también su imagen.")
    @ApiResponse(responseCode = "204", description = "Borrada")
    @ApiResponse(responseCode = "404", description = "No existe")
    public ResponseEntity<Void> borrar(@PathVariable Long id) {
        servicio.borrar(id);
        return ResponseEntity.noContent().build();
    }
}
