package es.ua.iw.hotel.hola;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import es.ua.iw.hotel.seguridad.SeguridadConfig;
import es.ua.iw.hotel.seguridad.SesionService;

/** Prueba del controlador sin necesidad de base de datos (JdbcTemplate simulado). */
@WebMvcTest(HolaController.class)
@Import(SeguridadConfig.class)
class HolaControllerTest {

    @Autowired
    private MockMvc mvc;

    /** La configuracion de seguridad valida la sesion de cada token (#9). */
    @MockitoBean
    private SesionService sesiones;

    @MockitoBean
    private JdbcTemplate jdbc;

    @Test
    void holaDevuelveMensajeYVersionDeLaBD() throws Exception {
        when(jdbc.queryForObject(anyString(), eq(String.class))).thenReturn("PostgreSQL 17 (simulado)");

        mvc.perform(get("/api/hola"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensaje").value("Hola mundo desde el backend del Hotel Imperial"))
                .andExpect(jsonPath("$.baseDatos").value("PostgreSQL 17 (simulado)"));
    }
}
