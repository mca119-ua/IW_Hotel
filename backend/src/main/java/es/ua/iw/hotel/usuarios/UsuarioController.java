package es.ua.iw.hotel.usuarios;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import es.ua.iw.hotel.comun.Respuestas;
import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.usuarios.dto.EstadoUsuarioPeticion;
import es.ua.iw.hotel.usuarios.dto.UsuarioDto;
import es.ua.iw.hotel.usuarios.dto.UsuarioPeticion;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/usuarios")
@Tag(name = "Usuarios", description = "Mantenimiento de las cuentas de clientes y del personal, solo para el "
        + "webmaster (CU-11, RF-08, RF-28).")
public class UsuarioController {

    private final UsuarioService servicio;

    public UsuarioController(UsuarioService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(summary = "Listar usuarios",
            description = "Por apellidos y nombre. Los filtros son opcionales y se combinan.")
    public List<UsuarioDto> listar(@RequestParam(required = false) Rol rol,
            @RequestParam(required = false) EstadoUsuario estado,
            @Parameter(description = "Palabras del nombre, los apellidos o el correo, sin distinguir mayúsculas ni "
                    + "tildes", example = "lucia") @RequestParam(required = false) String buscar) {
        return servicio.listar(rol, estado, buscar);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener un usuario")
    @ApiResponse(responseCode = "200", description = "Usuario")
    @ApiResponse(responseCode = "404", description = "No existe")
    public UsuarioDto obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @PostMapping
    @Operation(summary = "Crear un usuario",
            description = "La cuenta queda pendiente de activar y se envía a su correo un enlace de un solo uso (24 h) "
                    + "para elegir la contraseña.")
    @ApiResponse(responseCode = "201", description = "Creado; la cabecera Location tiene su URL")
    @ApiResponse(responseCode = "409", description = "Ya existe una cuenta con ese correo")
    public ResponseEntity<UsuarioDto> crear(@Valid @RequestBody UsuarioPeticion peticion) {
        UsuarioDto creado = servicio.crear(peticion);
        return Respuestas.creado(creado.id(), creado);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modificar un usuario",
            description = "Cambiar el rol cierra sus sesiones. Cambiar el correo lo deja sin confirmar y anula los "
                    + "enlaces enviados al anterior; si la cuenta estaba pendiente, se envía el enlace al correo nuevo.")
    @ApiResponse(responseCode = "200", description = "Modificado")
    @ApiResponse(responseCode = "404", description = "No existe")
    @ApiResponse(responseCode = "409", description = "El correo es de otra cuenta, es tu propio rol o es el único "
            + "webmaster activo")
    @ApiResponse(responseCode = "422", description = "Su titular eliminó la cuenta")
    public UsuarioDto actualizar(@PathVariable Long id, @Valid @RequestBody UsuarioPeticion peticion,
            @AuthenticationPrincipal Jwt jwt) {
        return servicio.actualizar(id, peticion, autor(jwt));
    }

    @PatchMapping("/{id}/estado")
    @Operation(summary = "Activar o desactivar un usuario",
            description = "Al desactivarlo se cierran sus sesiones y no puede entrar, pero conserva sus reservas (RF-28). "
                    + "Al activarlo recupera el acceso o, si nunca eligió contraseña, queda pendiente de activar.")
    @ApiResponse(responseCode = "200", description = "Estado cambiado")
    @ApiResponse(responseCode = "404", description = "No existe")
    @ApiResponse(responseCode = "409", description = "Es tu propia cuenta o el único webmaster activo")
    @ApiResponse(responseCode = "422", description = "Estado no permitido, cuenta pendiente de activar o eliminada")
    public UsuarioDto cambiarEstado(@PathVariable Long id, @Valid @RequestBody EstadoUsuarioPeticion peticion,
            @AuthenticationPrincipal Jwt jwt) {
        return servicio.cambiarEstado(id, peticion.estado(), autor(jwt));
    }

    @PostMapping("/{id}/enlace")
    @Operation(summary = "Enviar un enlace nuevo",
            description = "De activación (24 h) si la cuenta está pendiente o de cambio de contraseña (15 min) si está "
                    + "activa. Los enlaces anteriores dejan de valer.")
    @ApiResponse(responseCode = "202", description = "Enlace enviado")
    @ApiResponse(responseCode = "404", description = "No existe")
    @ApiResponse(responseCode = "422", description = "La cuenta está desactivada")
    public ResponseEntity<Void> reenviarEnlace(@PathVariable Long id) {
        servicio.reenviarEnlace(id);
        return ResponseEntity.accepted().build();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Borrar un usuario",
            description = "Solo si nunca ha tenido ni hecho reservas o bloqueos; si los tiene, hay que desactivarlo (RF-28).")
    @ApiResponse(responseCode = "204", description = "Borrado")
    @ApiResponse(responseCode = "404", description = "No existe")
    @ApiResponse(responseCode = "409", description = "Tiene reservas o bloqueos, es tu propia cuenta o el único "
            + "webmaster activo")
    public ResponseEntity<Void> borrar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        servicio.borrar(id, autor(jwt));
        return ResponseEntity.noContent().build();
    }

    private static Long autor(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
