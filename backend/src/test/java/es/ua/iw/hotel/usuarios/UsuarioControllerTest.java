package es.ua.iw.hotel.usuarios;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import es.ua.iw.hotel.comun.ConflictoException;
import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.modelo.Usuario;
import es.ua.iw.hotel.seguridad.Roles;
import es.ua.iw.hotel.seguridad.SeguridadConfig;
import es.ua.iw.hotel.seguridad.SesionService;
import es.ua.iw.hotel.usuarios.dto.UsuarioDto;

/** Permisos, validacion y codigos HTTP del mantenimiento de usuarios (#61). */
@WebMvcTest(UsuarioController.class)
@Import(SeguridadConfig.class)
class UsuarioControllerTest {

    private static final String NURIA = """
            {"nombre": "Nuria", "apellidos": "Campos", "email": "nuria@hotel.example", "rol": "RECEPCION"}""";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private UsuarioService servicio;

    @MockitoBean
    private SesionService sesiones;

    @ParameterizedTest
    @CsvSource({ "GET,", "GET,/4", "POST,", "PUT,/4", "PATCH,/4/estado", "POST,/4/enlace", "DELETE,/4" })
    void soloEntraElWebmaster(String metodo, String ruta) throws Exception {
        String url = "/api/v1/usuarios" + (ruta == null ? "" : ruta);
        HttpMethod m = HttpMethod.valueOf(metodo);
        mvc.perform(request(m, url)).andExpect(status().isUnauthorized());
        mvc.perform(request(m, url).with(rol(Rol.CLIENTE))).andExpect(status().isForbidden());
        mvc.perform(request(m, url).with(rol(Rol.RECEPCION))).andExpect(status().isForbidden());
        verifyNoInteractions(servicio);
    }

    @Test
    void listaConFiltrosYSinLaContrasena() throws Exception {
        Usuario u = Usuario.nuevoCliente("Lucía", "Martínez", "lucia@example.com", null, null, null, null, null, null,
                false);
        u.fijarContrasena("$2a$10$hash");
        when(servicio.listar(Rol.CLIENTE, EstadoUsuario.ACTIVO, "lucia")).thenReturn(List.of(UsuarioDto.de(u)));

        mvc.perform(get("/api/v1/usuarios?rol=CLIENTE&estado=ACTIVO&buscar=lucia").with(rol(Rol.WEBMASTER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("lucia@example.com"))
                .andExpect(jsonPath("$[0].estado").value("ACTIVO"))
                .andExpect(content().string(not(containsString("$2a$"))))
                .andExpect(content().string(not(containsString("assword"))));

        mvc.perform(get("/api/v1/usuarios?rol=JEFE").with(rol(Rol.WEBMASTER))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/usuarios?estado=OTRO").with(rol(Rol.WEBMASTER))).andExpect(status().isBadRequest());
    }

    @Test
    void crearDevuelve201ConSuUrl() throws Exception {
        when(servicio.crear(any())).thenReturn(new UsuarioDto(12L, "Nuria", "Campos", "nuria@hotel.example", null, null,
                null, null, null, null, Rol.RECEPCION, EstadoUsuario.PENDIENTE_ACTIVACION, false, false, null));

        mvc.perform(post("/api/v1/usuarios").with(rol(Rol.WEBMASTER)).contentType(MediaType.APPLICATION_JSON)
                .content(NURIA))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/v1/usuarios/12")))
                .andExpect(jsonPath("$.estado").value("PENDIENTE_ACTIVACION"));
    }

    @Test
    void losDatosNoValidosSeExplicanPorCampo() throws Exception {
        mvc.perform(put("/api/v1/usuarios/4").with(rol(Rol.WEBMASTER)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\": \" \", \"apellidos\": \"Campos\", \"email\": \"nuria\", \"telefono\": \"abc\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[*].campo", hasItem("nombre")))
                .andExpect(jsonPath("$.errores[*].campo", hasItem("email")))
                .andExpect(jsonPath("$.errores[*].campo", hasItem("rol")))
                .andExpect(jsonPath("$.errores[*].campo", hasItem("telefono")));
        mvc.perform(post("/api/v1/usuarios").with(rol(Rol.WEBMASTER)).contentType(MediaType.APPLICATION_JSON)
                .content(NURIA.replace("RECEPCION", "JEFE"))).andExpect(status().isBadRequest());
        mvc.perform(patch("/api/v1/usuarios/4/estado").with(rol(Rol.WEBMASTER)).contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andExpect(status().isBadRequest());
        verifyNoInteractions(servicio);
    }

    @Test
    void elAutorSaleDelToken() throws Exception {
        mvc.perform(patch("/api/v1/usuarios/4/estado").with(rol(Rol.WEBMASTER)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\": \"DESACTIVADO\"}")).andExpect(status().isOk());
        verify(servicio).cambiarEstado(4L, EstadoUsuario.DESACTIVADO, 1L);

        mvc.perform(put("/api/v1/usuarios/4").with(rol(Rol.WEBMASTER)).contentType(MediaType.APPLICATION_JSON)
                .content(NURIA)).andExpect(status().isOk());
        verify(servicio).actualizar(eq(4L), any(), eq(1L));

        mvc.perform(post("/api/v1/usuarios/4/enlace").with(rol(Rol.WEBMASTER))).andExpect(status().isAccepted());
        verify(servicio).reenviarEnlace(4L);
    }

    @Test
    void borrarDevuelve204O409() throws Exception {
        mvc.perform(delete("/api/v1/usuarios/5").with(rol(Rol.WEBMASTER))).andExpect(status().isNoContent());

        doThrow(new ConflictoException("Tiene reservas.")).when(servicio).borrar(4L, 1L);
        mvc.perform(delete("/api/v1/usuarios/4").with(rol(Rol.WEBMASTER)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Tiene reservas."));
    }

    private static RequestPostProcessor rol(Rol rol) {
        return jwt().jwt(j -> j.subject("1").claim("rol", rol.name())).authorities(Roles.autoridades(rol));
    }
}
