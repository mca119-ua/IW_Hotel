package es.ua.iw.hotel.cliente;

import java.util.List;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import es.ua.iw.hotel.cliente.dto.DatosPersonales;
import es.ua.iw.hotel.cliente.dto.PerfilDto;
import es.ua.iw.hotel.cliente.dto.PerfilPeticion;
import es.ua.iw.hotel.comun.RecursoNoEncontradoException;
import es.ua.iw.hotel.seguridad.SesionService;
import es.ua.iw.hotel.seguridad.SesionValidador;
import es.ua.iw.hotel.seguridad.dto.SesionDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/perfil")
@Tag(name = "Área de cliente: perfil", description = "Datos personales, ofertas, contraseña y sesiones del usuario de "
        + "la sesión, y descarga o eliminación de sus datos (CU-18, CU-19, RF-31 a RF-34).")
public class PerfilController {

    private final PerfilService perfil;
    private final SesionService sesiones;

    public PerfilController(PerfilService perfil, SesionService sesiones) {
        this.perfil = perfil;
        this.sesiones = sesiones;
    }

    @GetMapping
    @Operation(summary = "Mi perfil")
    @ApiResponse(responseCode = "200", description = "Datos personales")
    public PerfilDto consultar(@AuthenticationPrincipal Jwt jwt) {
        return perfil.perfil(usuario(jwt));
    }

    @PatchMapping
    @Operation(summary = "Editar mi perfil",
            description = "Cambia solo los campos enviados; un dato opcional enviado vacío se borra. Incluye activar o "
                    + "desactivar las ofertas (aceptaBoletin, RF-32). El correo no se cambia aquí.")
    @ApiResponse(responseCode = "200", description = "Perfil actualizado")
    @ApiResponse(responseCode = "400", description = "Algún campo no es válido (ver «errores»)")
    public PerfilDto actualizar(@Valid @RequestBody PerfilPeticion peticion, @AuthenticationPrincipal Jwt jwt) {
        return perfil.actualizar(usuario(jwt), peticion);
    }

    @PostMapping("/cambio-contrasena")
    @Operation(summary = "Pedir el enlace para cambiar la contraseña",
            description = "Envía al correo del usuario un enlace de un solo uso que caduca en 15 minutos. La contraseña "
                    + "nueva se elige con POST /api/v1/auth/contrasena; entonces se cierran todas las sesiones (RF-31).")
    @ApiResponse(responseCode = "202", description = "Enlace enviado")
    public ResponseEntity<Void> pedirCambioContrasena(@AuthenticationPrincipal Jwt jwt) {
        perfil.pedirCambioContrasena(usuario(jwt));
        return ResponseEntity.accepted().build();
    }

    @GetMapping("/sesiones")
    @Operation(summary = "Mis sesiones abiertas", description = "Marca con «actual» la de esta petición.")
    @ApiResponse(responseCode = "200", description = "Sesiones abiertas, la más reciente primero")
    public List<SesionDto> sesiones(@AuthenticationPrincipal Jwt jwt) {
        return sesiones.abiertas(usuario(jwt), sid(jwt));
    }

    @DeleteMapping("/sesiones/{id}")
    @Operation(summary = "Cerrar una sesión", description = "Su token deja de valer. Puede ser la actual.")
    @ApiResponse(responseCode = "204", description = "Sesión cerrada")
    @ApiResponse(responseCode = "404", description = "No existe o no es tuya")
    public ResponseEntity<Void> cerrarSesion(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        if (!sesiones.cerrarDeUsuario(usuario(jwt), id)) {
            throw new RecursoNoEncontradoException("Sesión", id);
        }
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/sesiones")
    @Operation(summary = "Cerrar las demás sesiones",
            description = "Cierra todas las sesiones abiertas menos la de esta petición (RF-31). Para cerrar también "
                    + "esta, POST /api/v1/auth/logout.")
    @ApiResponse(responseCode = "204", description = "Sesiones cerradas")
    public ResponseEntity<Void> cerrarOtras(@AuthenticationPrincipal Jwt jwt) {
        sesiones.cerrarOtras(usuario(jwt), sid(jwt));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/datos")
    @Operation(summary = "Descargar mis datos",
            description = "Fichero JSON con los datos personales y todas las reservas (RF-33).")
    @ApiResponse(responseCode = "200", description = "Fichero mis-datos-hotel-imperial.json")
    public ResponseEntity<DatosPersonales> datos(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("mis-datos-hotel-imperial.json").build().toString())
                .body(perfil.exportar(usuario(jwt)));
    }

    @DeleteMapping
    @Operation(summary = "Eliminar mi cuenta",
            description = "Solo clientes sin reservas pendientes (no canceladas y sin terminar). Borra los datos "
                    + "personales, cierra todas las sesiones y conserva las reservas pasadas sin nombre (RF-34).")
    @ApiResponse(responseCode = "204", description = "Cuenta eliminada")
    @ApiResponse(responseCode = "409", description = "Tiene reservas pendientes (se indican en el mensaje)")
    @ApiResponse(responseCode = "422", description = "Es una cuenta del personal del hotel")
    public ResponseEntity<Void> eliminar(@AuthenticationPrincipal Jwt jwt) {
        perfil.eliminar(usuario(jwt));
        return ResponseEntity.noContent().build();
    }

    private static Long usuario(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }

    private static String sid(Jwt jwt) {
        return jwt.getClaimAsString(SesionValidador.CLAIM_SESION);
    }
}
