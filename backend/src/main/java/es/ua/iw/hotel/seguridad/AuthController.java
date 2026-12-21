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
import es.ua.iw.hotel.seguridad.dto.EsperaActivacionPeticion;
import es.ua.iw.hotel.seguridad.dto.EstadoActivacion;
import es.ua.iw.hotel.seguridad.dto.MensajeRespuesta;
import es.ua.iw.hotel.seguridad.dto.NuevaContrasenaPeticion;
import es.ua.iw.hotel.seguridad.dto.RecuperarContrasenaPeticion;
import es.ua.iw.hotel.seguridad.dto.ReenvioActivacionPeticion;
import es.ua.iw.hotel.seguridad.dto.RegistroPeticion;
import es.ua.iw.hotel.seguridad.dto.RegistroRespuesta;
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
    private final RegistroService registro;
    private final RecuperacionService recuperacion;
    private final EsperaActivacionService esperas;

    public AuthController(TokenService tokens, SesionService sesiones, UsuarioRepository usuarios,
            EnlacesAcceso enlaces, RegistroService registro, RecuperacionService recuperacion,
            EsperaActivacionService esperas) {
        this.tokens = tokens;
        this.sesiones = sesiones;
        this.usuarios = usuarios;
        this.enlaces = enlaces;
        this.registro = registro;
        this.recuperacion = recuperacion;
        this.esperas = esperas;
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

    @PostMapping("/registro")
    @Operation(summary = "Registrar una cuenta de cliente",
            description = "Público (CU-02, RF-21, RNF-08). Crea la cuenta en PENDIENTE_ACTIVACION y envía al correo "
                    + "un enlace de un solo uso (caduca en 24 h) para elegir la contraseña. Si el correo ya existe, "
                    + "la respuesta es la misma para no revelarlo (RNF-07) y, si la cuenta ya está activa, no se crea nada. "
                    + "Devuelve siempre un identificador para esperar la activación durante una reserva (RF-42).")
    @ApiResponse(responseCode = "202", description = "Solicitud recibida (respuesta neutra)")
    @ApiResponse(responseCode = "400", description = "Falta algún campo obligatorio, un formato no es válido o no se aceptó la privacidad")
    public ResponseEntity<RegistroRespuesta> registro(@Valid @RequestBody RegistroPeticion peticion) {
        String identificador = registro.registrar(peticion);
        return ResponseEntity.accepted().body(new RegistroRespuesta(
                "Si el correo es válido, te hemos enviado un enlace para activar tu cuenta y elegir tu contraseña.",
                identificador));
    }

    @PostMapping("/activar")
    @Operation(summary = "Activar la cuenta con un enlace",
            description = "Público (CU-17, RF-06). Comprueba que el enlace de activación no ha caducado ni se ha usado, "
                    + "guarda la contraseña cifrada (BCrypt), confirma el correo y pasa la cuenta a ACTIVO.")
    @ApiResponse(responseCode = "204", description = "Cuenta activada y contraseña guardada")
    @ApiResponse(responseCode = "400", description = "La contraseña no cumple la regla (8-72 caracteres, letra y número)")
    @ApiResponse(responseCode = "410", description = "El enlace ha caducado, ya se ha usado o no existe")
    public ResponseEntity<Void> activar(@Valid @RequestBody NuevaContrasenaPeticion peticion) {
        enlaces.activarCuenta(peticion.token(), peticion.password());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/activacion/reenviar")
    @Operation(summary = "Reenviar el enlace de activación",
            description = "Público (CU-17). Envía un nuevo enlace de activación e invalida el anterior si existe una "
                    + "cuenta pendiente con ese correo. La respuesta es siempre la misma (RNF-07).")
    @ApiResponse(responseCode = "202", description = "Solicitud recibida (respuesta neutra)")
    @ApiResponse(responseCode = "400", description = "El correo falta o no tiene un formato válido")
    public ResponseEntity<MensajeRespuesta> reenviarActivacion(@Valid @RequestBody ReenvioActivacionPeticion peticion) {
        registro.reenviarActivacion(peticion.email());
        return ResponseEntity.accepted().body(new MensajeRespuesta(
                "Si existe una cuenta pendiente de activar con ese correo, te hemos enviado un nuevo enlace."));
    }

    @PostMapping("/activacion/estado")
    @Operation(summary = "Consultar si se ha activado la cuenta de un registro",
            description = "Público (RF-42). Con el identificador que devolvió el registro, indica si la cuenta ya está "
                    + "activada, aunque el enlace se haya abierto en otro dispositivo. No gasta el identificador. Si el "
                    + "correo ya tenía cuenta, responde siempre que no está activada (RNF-07).")
    @ApiResponse(responseCode = "200", description = "Estado de la activación")
    @ApiResponse(responseCode = "400", description = "Falta el identificador")
    @ApiResponse(responseCode = "410", description = "El identificador ha caducado, ya se ha canjeado o no existe")
    public EstadoActivacion estadoActivacion(@Valid @RequestBody EsperaActivacionPeticion peticion) {
        return new EstadoActivacion(esperas.activada(peticion.identificador()));
    }

    @PostMapping("/activacion/sesion")
    @Operation(summary = "Iniciar sesión tras activar la cuenta de un registro",
            description = "Público (RF-39). Canjea el identificador del registro por una sesión de la cuenta recién "
                    + "activada, sin volver a pedir la contraseña. Es de un solo uso. La sesión es la normal, sin "
                    + "«Recordarme».")
    @ApiResponse(responseCode = "200", description = "Sesión abierta y token emitido")
    @ApiResponse(responseCode = "400", description = "Falta el identificador")
    @ApiResponse(responseCode = "409", description = "La cuenta todavía no está activada")
    @ApiResponse(responseCode = "410", description = "El identificador ha caducado, ya se ha canjeado o no existe")
    public TokenRespuesta sesionTrasActivar(@Valid @RequestBody EsperaActivacionPeticion peticion,
            @Parameter(hidden = true) @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent) {
        return esperas.canjear(peticion.identificador(), userAgent);
    }

    @PostMapping("/recuperar")
    @Operation(summary = "Solicitar recuperación de contraseña",
            description = "Público (CU-17, RNF-07). Si existe una cuenta activa con ese correo, crea un enlace de un "
                    + "solo uso que caduca en 15 minutos y lo envía por correo. La respuesta es siempre la misma.")
    @ApiResponse(responseCode = "202", description = "Solicitud recibida (respuesta neutra)")
    @ApiResponse(responseCode = "400", description = "El correo falta o no tiene un formato válido")
    public ResponseEntity<MensajeRespuesta> recuperar(@Valid @RequestBody RecuperarContrasenaPeticion peticion) {
        recuperacion.solicitar(peticion.email());
        return ResponseEntity.accepted().body(new MensajeRespuesta(
                "Si existe una cuenta con ese correo, te hemos enviado un enlace para elegir una contraseña nueva."));
    }

    @PostMapping("/nueva-contrasena")
    @Operation(summary = "Establecer nueva contraseña con enlace de recuperación",
            description = "Público (CU-17, RF-31). Comprueba que el enlace de recuperación no ha caducado ni se ha "
                    + "usado, guarda la contraseña cifrada (BCrypt), marca el enlace como usado y cierra todas las "
                    + "sesiones abiertas del usuario.")
    @ApiResponse(responseCode = "204", description = "Contraseña actualizada y sesiones cerradas")
    @ApiResponse(responseCode = "400", description = "La contraseña no cumple la regla (8-72 caracteres, letra y número)")
    @ApiResponse(responseCode = "410", description = "El enlace ha caducado, ya se ha usado o no existe")
    public ResponseEntity<Void> nuevaContrasena(@Valid @RequestBody NuevaContrasenaPeticion peticion) {
        enlaces.restablecerContrasena(peticion.token(), peticion.password());
        return ResponseEntity.noContent().build();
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
