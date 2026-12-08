package es.ua.iw.hotel.cliente;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import es.ua.iw.hotel.cliente.dto.PerfilPeticion;
import es.ua.iw.hotel.comun.ConflictoException;
import es.ua.iw.hotel.modelo.EstadoReserva;
import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.reservas.ReservaService;
import es.ua.iw.hotel.reservas.dto.ReservaDto;
import es.ua.iw.hotel.seguridad.Roles;
import es.ua.iw.hotel.seguridad.SeguridadConfig;
import es.ua.iw.hotel.seguridad.SesionService;
import es.ua.iw.hotel.seguridad.dto.SesionDto;

/** Area de cliente: sesion obligatoria, mis reservas por estado, descargas y perfil. */
@WebMvcTest({ MisReservasController.class, PerfilController.class })
@Import({ SeguridadConfig.class, DocumentosReserva.class, AreaClienteControllerTest.Reloj.class })
class AreaClienteControllerTest {

    static class Reloj {
        @Bean
        Clock reloj() {
            return Clock.fixed(Instant.parse("2026-12-08T10:00:00Z"), ZoneId.of("Europe/Madrid"));
        }
    }

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private SesionService sesiones;

    @MockitoBean
    private ReservaService reservas;

    @MockitoBean
    private PerfilService perfil;

    private static JwtRequestPostProcessor lucia() {
        return jwt().jwt(j -> j.subject("4").claim("rol", "CLIENTE").claim("sid", "sesion-actual"))
                .authorities(Roles.autoridades(Rol.CLIENTE));
    }

    private static ReservaDto reserva(String localizador, EstadoReserva estado, String inicio, String fin) {
        ReservaDto r = DocumentosReservaTest.RESERVA;
        return new ReservaDto(localizador, estado, r.origen(), r.espacio(), OffsetDateTime.parse(inicio),
                OffsetDateTime.parse(fin), r.noches(), null, null, r.personas(), r.precioEspacio(), r.suplementos(),
                r.total(), r.pago(), r.cancelableHasta(), true, r.creadaEn(), null, null, null);
    }

    @Test
    void sinSesionDevuelve401() throws Exception {
        mvc.perform(get("/api/v1/mis-reservas")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/perfil")).andExpect(status().isUnauthorized());
    }

    @Test
    void misReservasSeSeparanPorEstadoYSeFiltranPorLocalizador() throws Exception {
        when(reservas.deCliente(4L)).thenReturn(List.of(
                reserva("IMP-2701-LEJANA", EstadoReserva.CONFIRMADA, "2027-07-01T15:00:00+02:00", "2027-07-03T12:00:00+02:00"),
                reserva("IMP-2612-ENCURS", EstadoReserva.CONFIRMADA, "2026-12-07T15:00:00+01:00", "2026-12-09T12:00:00+01:00"),
                reserva("IMP-2611-PASADA", EstadoReserva.CONFIRMADA, "2026-11-01T15:00:00+01:00", "2026-11-03T12:00:00+01:00"),
                reserva("IMP-2612-CANCEL", EstadoReserva.CANCELADA, "2027-01-01T15:00:00+01:00", "2027-01-02T12:00:00+01:00")));

        mvc.perform(get("/api/v1/mis-reservas").with(lucia()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.futuras[0].localizador").value("IMP-2612-ENCURS"))
                .andExpect(jsonPath("$.futuras[1].localizador").value("IMP-2701-LEJANA"))
                .andExpect(jsonPath("$.pasadas[0].localizador").value("IMP-2611-PASADA"))
                .andExpect(jsonPath("$.canceladas[0].localizador").value("IMP-2612-CANCEL"));

        mvc.perform(get("/api/v1/mis-reservas").param("localizador", "imp-2612").with(lucia()))
                .andExpect(jsonPath("$.futuras.length()").value(1))
                .andExpect(jsonPath("$.pasadas.length()").value(0))
                .andExpect(jsonPath("$.canceladas.length()").value(1));
    }

    @Test
    void elJustificanteSeDescargaEnPdf() throws Exception {
        when(reservas.consultar("IMP-2612-7KQ4ZP", 4L, false)).thenReturn(DocumentosReservaTest.RESERVA);
        when(perfil.perfil(4L)).thenReturn(DocumentosReservaTest.LUCIA);

        mvc.perform(get("/api/v1/mis-reservas/IMP-2612-7KQ4ZP/justificante").with(lucia()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"justificante-IMP-2612-7KQ4ZP.pdf\""));
    }

    @Test
    void elCalendarioDeUnaReservaCanceladaDevuelve409() throws Exception {
        when(reservas.consultar("IMP-2612-CANCEL", 4L, false)).thenReturn(
                reserva("IMP-2612-CANCEL", EstadoReserva.CANCELADA, "2027-01-01T15:00:00+01:00", "2027-01-02T12:00:00+01:00"));

        mvc.perform(get("/api/v1/mis-reservas/IMP-2612-CANCEL/calendario").with(lucia()))
                .andExpect(status().isConflict());
    }

    @Test
    void cancelarAceptaUnMotivoOpcional() throws Exception {
        when(reservas.cancelar(any(), eq(4L), eq(false), any())).thenReturn(DocumentosReservaTest.RESERVA);

        mvc.perform(post("/api/v1/mis-reservas/IMP-2612-7KQ4ZP/cancelar").with(lucia())
                .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\":\"Cambio de planes\"}"))
                .andExpect(status().isOk());
        verify(reservas).cancelar("IMP-2612-7KQ4ZP", 4L, false, "Cambio de planes");

        mvc.perform(post("/api/v1/mis-reservas/IMP-2612-7KQ4ZP/cancelar").with(lucia()))
                .andExpect(status().isOk());
        verify(reservas).cancelar(eq("IMP-2612-7KQ4ZP"), eq(4L), eq(false), isNull());
    }

    @Test
    void elPerfilValidaLosCampos() throws Exception {
        mvc.perform(patch("/api/v1/perfil").with(lucia()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"  \",\"telefono\":\"no-es-un-telefono\",\"fechaNacimiento\":\"2999-01-01\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[?(@.campo == 'nombre')]").exists())
                .andExpect(jsonPath("$.errores[?(@.campo == 'telefono')]").exists())
                .andExpect(jsonPath("$.errores[?(@.campo == 'fechaNacimiento')]").exists());
    }

    @Test
    void editarElPerfil() throws Exception {
        when(perfil.actualizar(eq(4L), any(PerfilPeticion.class))).thenReturn(DocumentosReservaTest.LUCIA);

        mvc.perform(patch("/api/v1/perfil").with(lucia()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"aceptaBoletin\":true,\"telefono\":\"\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("lucia.martinez@example.com"));
    }

    @Test
    void lasSesionesSeListanConLaActualMarcada() throws Exception {
        when(sesiones.abiertas(4L, "sesion-actual")).thenReturn(List.of(new SesionDto(12L, "Chrome · Windows", false,
                Instant.parse("2026-12-08T09:00:00Z"), Instant.parse("2026-12-08T09:59:00Z"),
                Instant.parse("2026-12-08T17:00:00Z"), true)));

        mvc.perform(get("/api/v1/perfil/sesiones").with(lucia()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].actual").value(true));

        mvc.perform(delete("/api/v1/perfil/sesiones/99").with(lucia())).andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/perfil/sesiones").with(lucia())).andExpect(status().isNoContent());
        verify(sesiones).cerrarOtras(4L, "sesion-actual");
    }

    @Test
    void cambioDeContrasenaYDescargaDeDatos() throws Exception {
        mvc.perform(post("/api/v1/perfil/cambio-contrasena").with(lucia())).andExpect(status().isAccepted());
        verify(perfil).pedirCambioContrasena(4L);

        mvc.perform(get("/api/v1/perfil/datos").with(lucia()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"mis-datos-hotel-imperial.json\""));
    }

    @Test
    void eliminarLaCuentaConReservasPendientesDevuelve409() throws Exception {
        org.mockito.Mockito.doThrow(new ConflictoException("Tienes reservas pendientes (IMP-2612-7KQ4ZP)."))
                .when(perfil).eliminar(4L);

        mvc.perform(delete("/api/v1/perfil").with(lucia()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Tienes reservas pendientes (IMP-2612-7KQ4ZP)."));
    }
}
