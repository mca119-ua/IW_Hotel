package es.ua.iw.hotel.seguridad;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import es.ua.iw.hotel.comun.RecursoNoEncontradoException;
import es.ua.iw.hotel.repositorio.UsuarioRepository;
import es.ua.iw.hotel.seguridad.dto.TokenPeticion;
import es.ua.iw.hotel.seguridad.dto.TokenRespuesta;
import es.ua.iw.hotel.seguridad.dto.UsuarioActual;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Autenticación", description = "Iniciar y cerrar sesión. Cada token pertenece a una sesión: deja de valer "
        + "al cerrarla, al caducar o, sin «Recordarme», tras un tiempo sin actividad (RNF-06).")
public class AuthController {

    private final TokenService tokens;
    private final SesionService sesiones;
    private final UsuarioRepository usuarios;

    public AuthController(TokenService tokens, SesionService sesiones, UsuarioRepository usuarios) {
        this.tokens = tokens;
        this.sesiones = sesiones;
        this.usuarios = usuarios;
    }

    @PostMapping("/token")
    @Operation(summary = "Iniciar sesión",
            description = "Abre una sesión y devuelve su token (JWT). Con «recordar» la sesión dura 30 días; sin él, "
                    + "dura unas horas y se cierra tras un tiempo sin actividad. Si el correo no existe, la contraseña "
                    + "es incorrecta o la cuenta no está activa, el error es el mismo (RNF-07).")
    @ApiResponse(responseCode = "200", description = "Sesión abierta y token emitido")
    @ApiResponse(responseCode = "400", description = "Faltan el correo o la contraseña")
    @ApiResponse(responseCode = "401", description = "Correo o contraseña incorrectos")
    public TokenRespuesta token(@Valid @RequestBody TokenPeticion peticion,
            @Parameter(hidden = true) @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent) {
        return tokens.emitir(peticion.email(), peticion.password(), peticion.recordarSesion(), userAgent);
    }

    @PostMapping("/logout")
    @Operation(summary = "Cerrar sesión",
            description = "Cierra la sesión del token enviado: a partir de ese momento el token devuelve 401.")
    @ApiResponse(responseCode = "204", description = "Sesión cerrada")
    @ApiResponse(responseCode = "401", description = "Sin token o con un token que ya no es válido")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal Jwt jwt) {
        sesiones.cerrar(jwt.getClaimAsString(SesionValidador.CLAIM_SESION));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/yo")
    @Operation(summary = "Usuario de la sesión",
            description = "Datos del usuario al que pertenece el token, con su rol y el estado de su cuenta.")
    @ApiResponse(responseCode = "200", description = "Usuario autenticado")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    public UsuarioActual yo(@AuthenticationPrincipal Jwt jwt) {
        Long id = Long.valueOf(jwt.getSubject());
        return usuarios.findById(id).map(UsuarioActual::de)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", id));
    }
}
