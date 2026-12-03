package es.ua.iw.hotel.catalogo;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import es.ua.iw.hotel.catalogo.dto.PeriodoTemporadaDto;
import es.ua.iw.hotel.catalogo.dto.PeriodoTemporadaPeticion;
import es.ua.iw.hotel.catalogo.dto.TipoHabitacionDto;
import es.ua.iw.hotel.comun.RecursoNoEncontradoException;
import es.ua.iw.hotel.modelo.NivelTemporada;
import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.seguridad.Roles;
import es.ua.iw.hotel.seguridad.SeguridadConfig;
import es.ua.iw.hotel.seguridad.SesionService;

/** Autorizacion por rol y formato de errores, sin base de datos (servicios simulados). */
@WebMvcTest({ TemporadaController.class, TipoHabitacionController.class, HabitacionController.class })
@Import(SeguridadConfig.class)
class SeguridadCatalogoTest {

    private static final String TEMPORADA = """
            {"nivel":"ALTA","fechaInicio":"2029-07-01","fechaFin":"2029-08-31"}""";

    @Autowired
    private MockMvc mvc;

    /** La configuracion de seguridad valida la sesion de cada token (#9). */
    @MockitoBean
    private SesionService sesiones;

    @MockitoBean
    private TemporadaService temporadas;

    @MockitoBean
    private TipoHabitacionService tipos;

    @MockitoBean
    private HabitacionService habitaciones;

    private static JwtRequestPostProcessor token(Rol rol) {
        return jwt().jwt(j -> j.subject("1").claim("rol", rol.name())).authorities(Roles.autoridades(rol));
    }

    @Test
    void laLecturaEsPublica() throws Exception {
        when(tipos.listar()).thenReturn(List.of(new TipoHabitacionDto(1L, "Doble vista mar", null, null)));

        mvc.perform(get("/api/v1/tipos-habitacion"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombre").value("Doble vista mar"));
    }

    @Test
    void escribirSinTokenDevuelve401() throws Exception {
        mvc.perform(post("/api/v1/temporadas/periodos").contentType(MediaType.APPLICATION_JSON).content(TEMPORADA))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.title").value("No autenticado"));
    }

    @Test
    void unClienteNoPuedeEscribir() throws Exception {
        mvc.perform(post("/api/v1/temporadas/periodos").with(token(Rol.CLIENTE))
                .contentType(MediaType.APPLICATION_JSON).content(TEMPORADA))
                .andExpect(status().isForbidden());
    }

    @Test
    void recepcionTampocoMantieneElCatalogo() throws Exception {
        mvc.perform(delete("/api/v1/temporadas/periodos/1").with(token(Rol.RECEPCION)))
                .andExpect(status().isForbidden());
    }

    @Test
    void elWebmasterCreaYRecibeLocation() throws Exception {
        when(temporadas.crearPeriodo(any(PeriodoTemporadaPeticion.class))).thenReturn(new PeriodoTemporadaDto(7L, NivelTemporada.ALTA,
                LocalDate.of(2029, 7, 1), LocalDate.of(2029, 8, 31)));

        mvc.perform(post("/api/v1/temporadas/periodos").with(token(Rol.WEBMASTER))
                .contentType(MediaType.APPLICATION_JSON).content(TEMPORADA))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/temporadas/periodos/7"))
                .andExpect(jsonPath("$.id").value(7));
    }

    @Test
    void losDatosNoValidosDevuelven400ConLosCampos() throws Exception {
        mvc.perform(post("/api/v1/temporadas/periodos").with(token(Rol.WEBMASTER))
                .contentType(MediaType.APPLICATION_JSON).content("{\"nivel\":\"ALTA\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[?(@.campo == 'fechaInicio')]").exists())
                .andExpect(jsonPath("$.errores[?(@.campo == 'fechaFin')]").exists());
    }

    @Test
    void unRecursoInexistenteDevuelve404() throws Exception {
        when(habitaciones.obtener(any(), any(Boolean.class)))
                .thenThrow(new RecursoNoEncontradoException("Habitación", 999));

        mvc.perform(get("/api/v1/habitaciones/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void lasInactivasSoloLasPideElPersonal() throws Exception {
        when(habitaciones.listar(any())).thenReturn(List.of());
        when(habitaciones.baja(1L)).thenReturn(Optional.empty());

        // Sin token, incluirInactivas se ignora; con token de recepcion se respeta
        mvc.perform(get("/api/v1/habitaciones").param("incluirInactivas", "true")).andExpect(status().isOk());
        verify(habitaciones).listar(new HabitacionService.Filtro(null, null, null, null, false));

        mvc.perform(get("/api/v1/habitaciones").param("incluirInactivas", "true").with(token(Rol.RECEPCION)))
                .andExpect(status().isOk());
        verify(habitaciones).listar(new HabitacionService.Filtro(null, null, null, null, true));

        mvc.perform(delete("/api/v1/habitaciones/1").with(token(Rol.WEBMASTER))).andExpect(status().isNoContent());
    }
}
