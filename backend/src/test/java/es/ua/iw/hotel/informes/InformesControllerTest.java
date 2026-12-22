package es.ua.iw.hotel.informes;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.seguridad.Roles;
import es.ua.iw.hotel.seguridad.SeguridadConfig;
import es.ua.iw.hotel.seguridad.SesionService;

/** Autorizacion, filtros y descargas de los informes (#62). Las cuentas se prueban en InformesServiceTest. */
@WebMvcTest(InformesController.class)
@Import({ SeguridadConfig.class, InformesService.class, ExportadorInformes.class, InformesControllerTest.Reloj.class })
class InformesControllerTest {

    /** 30 de noviembre a las 23:30 UTC: en el hotel ya es diciembre. */
    @TestConfiguration
    static class Reloj {
        @Bean
        Clock relojFijo() {
            return Clock.fixed(Instant.parse("2026-11-30T23:30:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private InformesRepository repositorio;

    @MockitoBean
    private SesionService sesiones;

    @BeforeEach
    void sinDatos() {
        when(repositorio.reservas(any())).thenReturn(List.of());
        when(repositorio.ocupacion(any())).thenReturn(List.of());
        when(repositorio.ingresos(any())).thenReturn(List.of());
        when(repositorio.salas(any())).thenReturn(List.of());
    }

    @ParameterizedTest
    @ValueSource(strings = { "resumen", "reservas", "ocupacion", "ingresos", "salas", "reservas/export?formato=csv",
            "ocupacion/export?formato=pdf" })
    void soloEntraElWebmaster(String informe) throws Exception {
        String url = "/api/v1/informes/" + informe;
        mvc.perform(get(url)).andExpect(status().isUnauthorized());
        mvc.perform(get(url).with(rol(Rol.CLIENTE))).andExpect(status().isForbidden());
        mvc.perform(get(url).with(rol(Rol.RECEPCION))).andExpect(status().isForbidden());
        mvc.perform(get(url).with(rol(Rol.WEBMASTER))).andExpect(status().isOk());
    }

    @Test
    void sinFechasUsaElMesEnCursoEnLaZonaDelHotel() throws Exception {
        mvc.perform(get("/api/v1/informes/resumen").with(rol(Rol.WEBMASTER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.desde").value("2026-12-01"))
                .andExpect(jsonPath("$.hasta").value("2026-12-31"))
                .andExpect(jsonPath("$.ocupacion").value(0.0));
    }

    @Test
    void agrupaPorDiaOPorMesConTodosLosPeriodos() throws Exception {
        mvc.perform(get("/api/v1/informes/reservas?desde=2026-11-01&hasta=2026-12-31").with(rol(Rol.WEBMASTER)))
                .andExpect(jsonPath("$.porPeriodo.length()").value(61));
        mvc.perform(get("/api/v1/informes/reservas?desde=2026-11-01&hasta=2026-12-31&agrupacion=MES")
                .with(rol(Rol.WEBMASTER)))
                .andExpect(jsonPath("$.porPeriodo.length()").value(2))
                .andExpect(jsonPath("$.porPeriodo[0].periodo").value("2026-11"));
    }

    @ParameterizedTest
    @CsvSource({
            "resumen?desde=2026-11-30&hasta=2026-11-01, 422", // al reves
            "resumen?desde=2025-01-01&hasta=2026-01-02, 422", // 367 dias
            "resumen?desde=2024-01-01&hasta=2024-12-31, 200", // año bisiesto completo
            "resumen?desde=0001-01-01&hasta=0001-01-02, 422",
            "resumen?desde=ayer, 400",
            "reservas?agrupacion=SEMANA, 400",
            "reservas/export, 400",
            "reservas/export?formato=xls, 400",
            "clientes/export?formato=csv, 404" })
    void validaLosParametros(String informe, int estado) throws Exception {
        mvc.perform(get("/api/v1/informes/" + informe).with(rol(Rol.WEBMASTER))).andExpect(status().is(estado));
    }

    @Test
    void exportaConElTipoElNombreYLosFiltros() throws Exception {
        String filtros = "&desde=2026-11-01&hasta=2026-11-30";
        mvc.perform(get("/api/v1/informes/salas/export?formato=csv" + filtros).with(rol(Rol.WEBMASTER)))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"informe-salas-2026-11-01-a-2026-11-30.csv\""))
                .andExpect(content().string(containsString("Desde;2026-11-01;Hasta;2026-11-30")));
        mvc.perform(get("/api/v1/informes/ingresos/export?formato=pdf" + filtros).with(rol(Rol.WEBMASTER)))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"informe-ingresos-2026-11-01-a-2026-11-30.pdf\""))
                .andExpect(content().string(containsString("%PDF-")));
        verify(repositorio).salas(eq(new RangoFechas(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30))));
    }

    private static RequestPostProcessor rol(Rol rol) {
        return jwt().jwt(j -> j.subject("1").claim("rol", rol.name())).authorities(Roles.autoridades(rol));
    }
}
