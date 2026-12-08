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
import es.ua.iw.hotel.seguridad.dto.EnlaceInfo;
import es.ua.iw.hotel.seguridad.dto.EnlacePeticion;
import es.ua.iw.hotel.seguridad.dto.NuevaContrasenaPeticion;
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
    private final EnlacesAcceso enlaces;

    public AuthController(TokenService tokens, SesionService sesiones, UsuarioRepository usuarios,
            EnlacesAcceso enlaces) {
        this.tokens = tokens;
        this.sesiones = sesiones;
        this.usuarios = usuarios;
        this.enlaces = enlaces;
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

    @PostMapping("/enlace")
    @Operation(summary = "Comprobar un enlace de contraseña",
            description = "Para la página que abre el enlace del correo: indica si sigue valiendo, para qué es y de "
                    + "quién, antes de pedir la contraseña. No requiere sesión.")
    @ApiResponse(responseCode = "200", description = "El enlace vale")
    @ApiResponse(responseCode = "410", description = "El enlace ha caducado, ya se ha usado o no existe")
    public EnlaceInfo comprobarEnlace(@Valid @RequestBody EnlacePeticion peticion) {
        return enlaces.comprobar(peticion.token())
                .map(e -> new EnlaceInfo(e.token().getTipo(), e.usuario().getNombre(), e.usuario().getEmail(),
                        e.token().getCaducaEn()))
                .orElseThrow(EnlacesAcceso.EnlaceNoValidoException::new);
    }

    @PostMapping("/contrasena")
    @Operation(summary = "Elegir la contraseña con un enlace",
            description = "Guarda la contraseña elegida desde un enlace de un solo uso (CU-17) y lo gasta. Confirma el "
                    + "correo y activa la cuenta pendiente. Si el enlace es de cambio o recuperación, cierra todas las "
                    + "sesiones abiertas: hay que volver a iniciar sesión. No requiere sesión.")
    @ApiResponse(responseCode = "204", description = "Contraseña guardada")
    @ApiResponse(responseCode = "400", description = "La contraseña no cumple la regla (8-72 caracteres, letra y número)")
    @ApiResponse(responseCode = "410", description = "El enlace ha caducado, ya se ha usado o no existe")
    public ResponseEntity<Void> elegirContrasena(@Valid @RequestBody NuevaContrasenaPeticion peticion) {
        enlaces.elegirContrasena(peticion.token(), peticion.password());
        return ResponseEntity.noContent().build();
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
