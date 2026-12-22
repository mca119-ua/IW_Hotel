package es.ua.iw.hotel.seguridad;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import es.ua.iw.hotel.comun.ConflictoException;
import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.modelo.Usuario;
import es.ua.iw.hotel.repositorio.UsuarioRepository;
import es.ua.iw.hotel.seguridad.dto.SesionInfo;
import es.ua.iw.hotel.seguridad.dto.TokenRespuesta;
import es.ua.iw.hotel.seguridad.dto.UsuarioActual;

/** Inicio y cierre de sesion, y rechazo de los tokens cuya sesion ya no vale. */
@WebMvcTest(AuthController.class)
@Import(SeguridadConfig.class)
class AuthControllerTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @MockitoBean
    private TokenService tokens;

    @MockitoBean
    private SesionService sesiones;

    @MockitoBean
    private UsuarioRepository usuarios;

    @MockitoBean
    private EnlacesAcceso enlaces;

    @MockitoBean
    private RegistroService registro;

    @MockitoBean
    private RecuperacionService recuperacion;

    @MockitoBean
    private EsperaActivacionService esperas;

    @Test
    void recuperarContrasenaEsPublicoDevuelve202YValidaCorreo() throws Exception {
        mvc.perform(post("/api/v1/auth/recuperar").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"lucia.martinez@example.com\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.mensaje").isNotEmpty());
        verify(recuperacion).solicitar("lucia.martinez@example.com");

        mvc.perform(post("/api/v1/auth/recuperar").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"invalido\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[?(@.campo == 'email')]").exists());
    }

    @Test
    void nuevaContrasenaValidaReglaYDevuelve410SiElEnlaceNoVale() throws Exception {
        mvc.perform(post("/api/v1/auth/nueva-contrasena").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"rec\",\"password\":\"corta1\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[?(@.campo == 'password')]").exists());

        mvc.perform(post("/api/v1/auth/nueva-contrasena").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"rec\",\"password\":\"Imperial2027!\"}"))
                .andExpect(status().isNoContent());
        verify(enlaces).restablecerContrasena("rec", "Imperial2027!");

        when(enlaces.restablecerContrasena("caducado", "Imperial2027!"))
                .thenThrow(new EnlacesAcceso.EnlaceNoValidoException());
        mvc.perform(post("/api/v1/auth/nueva-contrasena").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"caducado\",\"password\":\"Imperial2027!\"}"))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.detail").isNotEmpty());
    }

    @Test
    void registroEsPublicoDevuelve202YValidaCamposYPrivacidad() throws Exception {
        String valido = """
                {
                  "nombre": "Carlos",
                  "apellidos": "Navarro Gómez",
                  "fechaNacimiento": "1995-04-12",
                  "nacionalidad": "Española",
                  "email": "carlos.navarro@example.com",
                  "telefono": "+34 612 345 678",
                  "paisResidencia": "España",
                  "codigoPostal": "03001",
                  "ciudad": "Alicante",
                  "privacidad": true
                }
                """;
        when(registro.registrar(org.mockito.ArgumentMatchers.any())).thenReturn("identificador");
        mvc.perform(post("/api/v1/auth/registro").contentType(MediaType.APPLICATION_JSON).content(valido))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.identificador").value("identificador"))
                .andExpect(jsonPath("$.mensaje").isNotEmpty());
        verify(registro).registrar(org.mockito.ArgumentMatchers.any());

        String sinPrivacidadNiDatos = """
                {
                  "nombre": "",
                  "email": "no-es-correo",
                  "privacidad": false
                }
                """;
        mvc.perform(post("/api/v1/auth/registro").contentType(MediaType.APPLICATION_JSON).content(sinPrivacidadNiDatos))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[?(@.campo == 'nombre')]").exists())
                .andExpect(jsonPath("$.errores[?(@.campo == 'email')]").exists())
                .andExpect(jsonPath("$.errores[?(@.campo == 'privacidad')]").exists());
    }

    @Test
    void esperarLaActivacionEsPublicoYDistingueSinActivarYNoValido() throws Exception {
        String cuerpo = "{\"identificador\":\"abc\"}";
        when(esperas.activada("abc")).thenReturn(true);
        mvc.perform(post("/api/v1/auth/activacion/estado").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activada").value(true));

        when(esperas.canjear(eq("abc"), org.mockito.ArgumentMatchers.any()))
                .thenThrow(new ConflictoException("La cuenta todavía no está activada."))
                .thenThrow(new EsperaActivacionService.EsperaNoValidaException());
        mvc.perform(post("/api/v1/auth/activacion/sesion").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/v1/auth/activacion/sesion").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.detail").isNotEmpty());

        mvc.perform(post("/api/v1/auth/activacion/estado").contentType(MediaType.APPLICATION_JSON)
                .content("{\"identificador\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void activarCuentaValidaContrasenaYDevuelve410SiElEnlaceNoVale() throws Exception {
        mvc.perform(post("/api/v1/auth/activar").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"bueno\",\"password\":\"corta1\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[?(@.campo == 'password')]").exists());

        mvc.perform(post("/api/v1/auth/activar").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"bueno\",\"password\":\"Imperial2027!\"}"))
                .andExpect(status().isNoContent());
        verify(enlaces).activarCuenta("bueno", "Imperial2027!");

        when(enlaces.activarCuenta("caducado", "Imperial2027!"))
                .thenThrow(new EnlacesAcceso.EnlaceNoValidoException());
        mvc.perform(post("/api/v1/auth/activar").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"caducado\",\"password\":\"Imperial2027!\"}"))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.detail").isNotEmpty());
    }

    @Test
    void reenviarActivacionEsPublicoYValidaCorreo() throws Exception {
        mvc.perform(post("/api/v1/auth/activacion/reenviar").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"carlos.navarro@example.com\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.mensaje").isNotEmpty());
        verify(registro).reenviarActivacion("carlos.navarro@example.com");

        mvc.perform(post("/api/v1/auth/activacion/reenviar").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"mal\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[?(@.campo == 'email')]").exists());
    }

    @Test
    void comprobarUnEnlaceEsPublicoYSiNoValeDevuelve410() throws Exception {
        Usuario u = EnlacesAccesoTest.usuario(EstadoUsuario.PENDIENTE_ACTIVACION);
        es.ua.iw.hotel.modelo.TokenAcceso t = new es.ua.iw.hotel.modelo.TokenAcceso(4L, "hash",
                es.ua.iw.hotel.modelo.TipoToken.ACTIVACION, java.time.Instant.parse("2026-12-09T10:00:00Z"));
        when(enlaces.comprobar("bueno")).thenReturn(java.util.Optional.of(new EnlacesAcceso.EnlaceVigente(t, u)));

        mvc.perform(post("/api/v1/auth/enlace").contentType(MediaType.APPLICATION_JSON).content("{\"token\":\"bueno\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("ACTIVACION"))
                .andExpect(jsonPath("$.nombre").value("Lucía"));
        mvc.perform(post("/api/v1/auth/enlace").contentType(MediaType.APPLICATION_JSON).content("{\"token\":\"malo\"}"))
                .andExpect(status().isGone());
    }

    @Test
    void elegirLaContrasenaValidaLaReglaYUsaElEnlace() throws Exception {
        mvc.perform(post("/api/v1/auth/contrasena").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"bueno\",\"password\":\"corta1\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[?(@.campo == 'password')]").exists());
        mvc.perform(post("/api/v1/auth/contrasena").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"bueno\",\"password\":\"sinnumeros\"}"))
                .andExpect(status().isBadRequest());

        mvc.perform(post("/api/v1/auth/contrasena").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"bueno\",\"password\":\"Imperial2027!\"}"))
                .andExpect(status().isNoContent());
        verify(enlaces).elegirContrasena("bueno", "Imperial2027!");

        when(enlaces.elegirContrasena("malo", "Imperial2027!")).thenThrow(new EnlacesAcceso.EnlaceNoValidoException());
        mvc.perform(post("/api/v1/auth/contrasena").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"malo\",\"password\":\"Imperial2027!\"}"))
                .andExpect(status().isGone());
    }

    /** Token real, firmado con la clave de la aplicacion, de la sesion «sid». */
    private String token(String sid) {
        JwtClaimsSet.Builder b = JwtClaimsSet.builder().issuer(TokenService.EMISOR).subject("7")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(600)).claim("rol", "CLIENTE");
        if (sid != null) {
            b.claim(SesionValidador.CLAIM_SESION, sid);
        }
        JwtClaimsSet claims = b.build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    @Test
    void iniciarSesionPasaRecordarmeYElNavegador() throws Exception {
        UsuarioActual u = new UsuarioActual(7L, "Lucía", "Martínez", "lucia@example.com", Rol.CLIENTE,
                EstadoUsuario.ACTIVO);
        when(tokens.emitir("lucia@example.com", "secreta", true, "Chrome/131 Windows"))
                .thenReturn(new TokenRespuesta("tkn", "Bearer", 2592000, u,
                        new SesionInfo(true, Instant.parse("2027-01-02T10:00:00Z"), null)));

        mvc.perform(post("/api/v1/auth/token").header("User-Agent", "Chrome/131 Windows")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"lucia@example.com\",\"password\":\"secreta\",\"recordar\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.rol").value("CLIENTE"))
                .andExpect(jsonPath("$.sesion.recordar").value(true));
    }

    @Test
    void credencialesIncorrectasDevuelven401() throws Exception {
        when(tokens.emitir(anyString(), anyString(), eq(false), org.mockito.ArgumentMatchers.any()))
                .thenThrow(new CredencialesInvalidasException());

        mvc.perform(post("/api/v1/auth/token").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"lucia@example.com\",\"password\":\"mal\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Correo o contraseña incorrectos."));
    }

    @Test
    void cerrarSesionCierraLaSesionDelToken() throws Exception {
        mvc.perform(post("/api/v1/auth/logout")
                .with(jwt().jwt(j -> j.subject("7").claim(SesionValidador.CLAIM_SESION, "abc"))))
                .andExpect(status().isNoContent());

        verify(sesiones).cerrar("abc");
    }

    @Test
    void cerrarSesionSinTokenDevuelve401() throws Exception {
        mvc.perform(post("/api/v1/auth/logout")).andExpect(status().isUnauthorized());
        verifyNoInteractions(tokens);
    }

    @Test
    void unTokenCuyaSesionSigueAbiertaFunciona() throws Exception {
        when(sesiones.validar("abierta")).thenReturn(true);
        Usuario u = mock(Usuario.class);
        when(u.getId()).thenReturn(7L);
        when(u.getRol()).thenReturn(Rol.CLIENTE);
        when(u.getEstado()).thenReturn(EstadoUsuario.ACTIVO);
        when(usuarios.findById(7L)).thenReturn(Optional.of(u));

        mvc.perform(get("/api/v1/auth/yo").header("Authorization", "Bearer " + token("abierta")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ACTIVO"));
    }

    @Test
    void unTokenCuyaSesionSeHaCerradoDevuelve401() throws Exception {
        when(sesiones.validar("cerrada")).thenReturn(false);

        mvc.perform(get("/api/v1/auth/yo").header("Authorization", "Bearer " + token("cerrada")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unTokenSinSesionDevuelve401() throws Exception {
        when(sesiones.validar(null)).thenReturn(false);

        mvc.perform(get("/api/v1/auth/yo").header("Authorization", "Bearer " + token(null)))
                .andExpect(status().isUnauthorized());
    }
}
