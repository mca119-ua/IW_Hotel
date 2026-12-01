package es.ua.iw.hotel.seguridad;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import es.ua.iw.hotel.comun.RecursoNoEncontradoException;
import es.ua.iw.hotel.repositorio.UsuarioRepository;
import es.ua.iw.hotel.seguridad.dto.TokenPeticion;
import es.ua.iw.hotel.seguridad.dto.TokenRespuesta;
import es.ua.iw.hotel.seguridad.dto.UsuarioActual;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Autenticación", description = "Obtener un token de acceso para las operaciones protegidas.")
public class AuthController {

    private final TokenService tokens;
    private final UsuarioRepository usuarios;

    public AuthController(TokenService tokens, UsuarioRepository usuarios) {
        this.tokens = tokens;
        this.usuarios = usuarios;
    }

    @PostMapping("/token")
    @Operation(summary = "Obtener un token de acceso",
            description = "Devuelve un JWT para un usuario con la cuenta activada. Si el correo no existe, la "
                    + "contraseña es incorrecta o la cuenta no está activa, el error es el mismo (RNF-07).")
    @ApiResponse(responseCode = "200", description = "Token emitido")
    @ApiResponse(responseCode = "400", description = "Faltan el correo o la contraseña")
    @ApiResponse(responseCode = "401", description = "Correo o contraseña incorrectos")
    public TokenRespuesta token(@Valid @RequestBody TokenPeticion peticion) {
        return tokens.emitir(peticion.email(), peticion.password());
    }

    @GetMapping("/yo")
    @Operation(summary = "Usuario del token", description = "Datos del usuario al que pertenece el token enviado.")
    @ApiResponse(responseCode = "200", description = "Usuario autenticado")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    public UsuarioActual yo(@AuthenticationPrincipal Jwt jwt) {
        Long id = Long.valueOf(jwt.getSubject());
        return usuarios.findById(id).map(UsuarioActual::de)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", id));
    }
}
