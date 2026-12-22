package es.ua.iw.hotel.catalogo;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MultipartFile;

import es.ua.iw.hotel.catalogo.dto.FotoDto;
import es.ua.iw.hotel.catalogo.dto.FotoPeticion;
import es.ua.iw.hotel.comun.ImagenNoValidaException;
import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.seguridad.Roles;
import es.ua.iw.hotel.seguridad.SeguridadConfig;
import es.ua.iw.hotel.seguridad.SesionService;

/** Subida y descarga de fotos, sin base de datos (servicio simulado). */
@WebMvcTest(FotoController.class)
@Import(SeguridadConfig.class)
class FotoControllerTest {

    private static final MockMultipartFile PNG = new MockMultipartFile("fichero", "foto.png", "image/png",
            TipoImagenTest.PNG);

    @Autowired
    private MockMvc mvc;

    /** La configuracion de seguridad valida la sesion de cada token (#9). */
    @MockitoBean
    private SesionService sesiones;

    @MockitoBean
    private FotoService servicio;

    private static JwtRequestPostProcessor token(Rol rol) {
        return jwt().jwt(j -> j.subject("1").claim("rol", rol.name())).authorities(Roles.autoridades(rol));
    }

    @Test
    void elWebmasterSubeUnaFotoComoFichero() throws Exception {
        when(servicio.subirAEspacio(eq(5L), any(MultipartFile.class), eq(new FotoPeticion(2, true))))
                .thenReturn(new FotoDto(9L, "/api/v1/fotos/9/imagen", "image/png", 12, 2, true));

        mvc.perform(multipart("/api/v1/espacios/5/fotos").file(PNG).param("orden", "2").param("principal", "true")
                .with(token(Rol.WEBMASTER)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/fotos/9"))
                .andExpect(jsonPath("$.url").value("/api/v1/fotos/9/imagen"))
                .andExpect(jsonPath("$.tipo").value("image/png"));
    }

    @Test
    void subirSinTokenDevuelve401YNoLlegaAlServicio() throws Exception {
        mvc.perform(multipart("/api/v1/espacios/5/fotos").file(PNG)).andExpect(status().isUnauthorized());
        verifyNoInteractions(servicio);
    }

    @Test
    void recepcionNoPuedeSubirFotos() throws Exception {
        mvc.perform(multipart("/api/v1/espacios/5/fotos").file(PNG).with(token(Rol.RECEPCION)))
                .andExpect(status().isForbidden());
    }

    @Test
    void sinFicheroDevuelve400() throws Exception {
        mvc.perform(multipart("/api/v1/espacios/5/fotos").param("orden", "1").with(token(Rol.WEBMASTER)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("fichero"));
    }

    @Test
    void unFicheroQueNoEsImagenDevuelve415() throws Exception {
        when(servicio.subirAEspacio(eq(5L), any(), any())).thenThrow(new ImagenNoValidaException("No es una imagen"));

        mvc.perform(multipart("/api/v1/espacios/5/fotos")
                .file(new MockMultipartFile("fichero", "x.jpg", "image/jpeg", "hola".getBytes()))
                .with(token(Rol.WEBMASTER)))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.title").value("Imagen no admitida"));
    }

    @Test
    void laImagenEsPublicaYSeSirveConSuTipo() throws Exception {
        when(servicio.imagen(9L)).thenReturn(new FotoService.Imagen("image/png", TipoImagenTest.PNG));

        mvc.perform(get("/api/v1/fotos/9/imagen"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(TipoImagenTest.PNG))
                .andExpect(header().string("Cache-Control", "max-age=86400, public"));
    }
}
