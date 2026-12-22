package es.ua.iw.hotel.contacto;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import es.ua.iw.hotel.contacto.dto.MensajeContactoDto;
import es.ua.iw.hotel.contacto.dto.MensajeContactoPeticion;
import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.seguridad.Roles;
import es.ua.iw.hotel.seguridad.SeguridadConfig;
import es.ua.iw.hotel.seguridad.SesionService;

/** Formulario de contacto: envio publico, validacion y lectura solo del webmaster. */
@WebMvcTest(ContactoController.class)
@Import(SeguridadConfig.class)
class ContactoControllerTest {

    private static final String MENSAJE = """
            {"nombre":"Ana Ruiz","email":"ana.ruiz@example.com",
             "mensaje":"¿El aparcamiento se puede reservar junto con la habitación?","privacidad":true}""";

    private static final MensajeContactoDto GUARDADO = new MensajeContactoDto(5L, "Ana Ruiz",
            "ana.ruiz@example.com", "¿El aparcamiento se puede reservar junto con la habitación?",
            Instant.parse("2026-12-08T10:00:00Z"));

    @Autowired
    private MockMvc mvc;

    /** La configuracion de seguridad valida la sesion de cada token (#9). */
    @MockitoBean
    private SesionService sesiones;

    @MockitoBean
    private MensajeContactoService servicio;

    private static JwtRequestPostProcessor token(Rol rol) {
        return jwt().jwt(j -> j.subject("1").claim("rol", rol.name())).authorities(Roles.autoridades(rol));
    }

    @Test
    void enviarUnMensajeEsPublicoYDevuelve201() throws Exception {
        when(servicio.crear(any(MensajeContactoPeticion.class))).thenReturn(GUARDADO);

        mvc.perform(post("/api/v1/contacto").contentType(MediaType.APPLICATION_JSON).content(MENSAJE))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.nombre").value("Ana Ruiz"));

        verify(servicio).crear(any(MensajeContactoPeticion.class));
    }

    @Test
    void sinAceptarLaPrivacidadDevuelve400() throws Exception {
        String sinPrivacidad = MENSAJE.replace("\"privacidad\":true", "\"privacidad\":false");

        mvc.perform(post("/api/v1/contacto").contentType(MediaType.APPLICATION_JSON).content(sinPrivacidad))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[?(@.campo == 'privacidad')]").exists());
    }

    @Test
    void losDatosNoValidosDevuelven400ConLosCampos() throws Exception {
        mvc.perform(post("/api/v1/contacto").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"\",\"email\":\"no-es-correo\",\"mensaje\":\"\",\"privacidad\":true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[?(@.campo == 'nombre')]").exists())
                .andExpect(jsonPath("$.errores[?(@.campo == 'email')]").exists())
                .andExpect(jsonPath("$.errores[?(@.campo == 'mensaje')]").exists());
    }

    @Test
    void listarSinTokenDevuelve401() throws Exception {
        mvc.perform(get("/api/v1/contacto")).andExpect(status().isUnauthorized());
    }

    @Test
    void unClienteNoPuedeListarLosMensajes() throws Exception {
        mvc.perform(get("/api/v1/contacto").with(token(Rol.CLIENTE))).andExpect(status().isForbidden());
    }

    @Test
    void elWebmasterListaLosMensajes() throws Exception {
        when(servicio.listar()).thenReturn(List.of(GUARDADO));

        mvc.perform(get("/api/v1/contacto").with(token(Rol.WEBMASTER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("ana.ruiz@example.com"));
    }
}
