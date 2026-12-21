package es.ua.iw.hotel.recepcion;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import es.ua.iw.hotel.modelo.EstadoPago;
import es.ua.iw.hotel.modelo.EstadoReserva;
import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.MetodoPago;
import es.ua.iw.hotel.modelo.OrigenReserva;
import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.modelo.TipoEspacio;
import es.ua.iw.hotel.recepcion.dto.BloqueoDto;
import es.ua.iw.hotel.recepcion.dto.CobroDto;
import es.ua.iw.hotel.recepcion.dto.PanelDiaDto;
import es.ua.iw.hotel.recepcion.dto.ReservaRecepcionDto;
import es.ua.iw.hotel.reservas.ReservaService;
import es.ua.iw.hotel.reservas.dto.ReservaDto;
import es.ua.iw.hotel.seguridad.Roles;
import es.ua.iw.hotel.seguridad.SeguridadConfig;
import es.ua.iw.hotel.seguridad.SesionService;

/** Autorizacion y validacion de los endpoints de recepcion (#39). */
@WebMvcTest(RecepcionController.class)
@Import(SeguridadConfig.class)
class RecepcionControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private RecepcionService servicio;

    @MockitoBean
    private RecepcionPanelService panelService;

    @MockitoBean
    private ReservaService reservaService;

    @MockitoBean
    private SesionService sesiones;

    @Test
    void panelBuscadorClientesYCobrosRequierenRecepcionYRespondenCorrectamente() throws Exception {
        OffsetDateTime ahora = OffsetDateTime.parse("2026-12-10T11:00:00+01:00");
        when(panelService.panel(LocalDate.of(2026, 12, 10))).thenReturn(new PanelDiaDto(LocalDate.of(2026, 12, 10),
                List.of(), List.of(), new PanelDiaDto.OcupacionDia(40, 2, 1, 3, 0, 0), List.of()));
        when(panelService.buscarReservas("IMP", "lucia", "611", EstadoReserva.CONFIRMADA, LocalDate.of(2026, 12, 10),
                TipoEspacio.HABITACION)).thenReturn(List.of());
        when(panelService.listarClientes("lucia")).thenReturn(List.of());
        when(panelService.clientesAlojados(null)).thenReturn(List.of());
        when(panelService.pagosPendientes()).thenReturn(List.of());
        when(panelService.registrarCobro(eq("IMP-2612-AAA111"), any())).thenReturn(new CobroDto(50L, "IMP-2612-AAA111",
                MetodoPago.EN_HOTEL, EstadoPago.PAGADO, new BigDecimal("240.00"), ahora, new BigDecimal("240.00"),
                new BigDecimal("240.00"), BigDecimal.ZERO));

        var recep = jwt().jwt(j -> j.subject("2").claim("rol", "RECEPCION")).authorities(Roles.autoridades(Rol.RECEPCION));

        mvc.perform(get("/api/v1/recepcion/panel").param("fecha", "2026-12-10").with(recep))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ocupacion.habitacionesTotales").value(40));

        mvc.perform(get("/api/v1/recepcion/reservas")
                .param("localizador", "IMP").param("cliente", "lucia").param("telefono", "611")
                .param("estado", "CONFIRMADA").param("entrada", "2026-12-10").param("tipo", "HABITACION")
                .with(recep))
                .andExpect(status().isOk());

        mvc.perform(get("/api/v1/recepcion/clientes").param("buscar", "lucia").with(recep))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/recepcion/clientes/alojados").with(recep))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/recepcion/pagos/pendientes").with(recep))
                .andExpect(status().isOk());

        mvc.perform(post("/api/v1/recepcion/reservas/IMP-2612-AAA111/pagos")
                .with(recep)
                .contentType(MediaType.APPLICATION_JSON).content("{\"importe\":240.00}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("PAGADO"));

        mvc.perform(post("/api/v1/recepcion/reservas/IMP-2612-AAA111/cancelar")
                .with(recep)
                .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\":\"No presentado\"}"))
                .andExpect(status().isOk());
        verify(reservaService).cancelar("IMP-2612-AAA111", 2L, true, "No presentado");

        mvc.perform(patch("/api/v1/recepcion/reservas/IMP-2612-AAA111")
                .param("simular", "true").with(recep)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"entrada\":\"2027-07-01\",\"salida\":\"2027-07-04\"}"))
                .andExpect(status().isOk());
        verify(reservaService).modificar(eq("IMP-2612-AAA111"), eq(2L), eq(true), any(), eq(true));
    }

    @Test
    void soloRecepcionYWebmasterPuedenUsarEstosEndpoints() throws Exception {
        String cuerpoBloqueo = """
                {
                  "espacioId": 10,
                  "desde": "2027-07-10T15:00:00+02:00",
                  "hasta": "2027-07-12T12:00:00+02:00",
                  "motivo": "Mantenimiento"
                }
                """;
        mvc.perform(post("/api/v1/recepcion/bloqueos").contentType(MediaType.APPLICATION_JSON).content(cuerpoBloqueo))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/recepcion/bloqueos")
                .with(jwt().jwt(j -> j.subject("7").claim("rol", "CLIENTE")).authorities(Roles.autoridades(Rol.CLIENTE)))
                .contentType(MediaType.APPLICATION_JSON).content(cuerpoBloqueo))
                .andExpect(status().isForbidden());
    }

    @Test
    void recepcionCreaReservaYBloqueoYDesbloquea() throws Exception {
        OffsetDateTime ahora = OffsetDateTime.parse("2026-12-10T11:00:00+01:00");
        ReservaDto reserva = new ReservaDto("IMP-2612-7KQ4ZP", EstadoReserva.CONFIRMADA, OrigenReserva.RECEPCION,
                new ReservaDto.EspacioReservado(TipoEspacio.HABITACION, 10L, "Habitación 204", 2L, "Doble superior"),
                OffsetDateTime.parse("2027-06-28T15:00:00+02:00"), OffsetDateTime.parse("2027-07-02T12:00:00+02:00"),
                4, null, null, 2, new BigDecimal("480.00"), List.of(), new BigDecimal("480.00"),
                new ReservaDto.PagoReserva(MetodoPago.EN_HOTEL, EstadoPago.PENDIENTE, new BigDecimal("480.00"),
                        new BigDecimal("0.00"), new BigDecimal("480.00"), new BigDecimal("0.00"),
                    new BigDecimal("0.00"), null),
                OffsetDateTime.parse("2027-06-26T15:00:00+02:00"), true, ahora, null, null, null);
        ReservaRecepcionDto dto = new ReservaRecepcionDto(reserva,
                new ReservaRecepcionDto.ResumenUsuario(15L, "Ana", "Pérez", "ana@example.com", "+34 611 222 333",
                        EstadoUsuario.PENDIENTE_ACTIVACION),
                new ReservaRecepcionDto.ResumenUsuario(2L, "María", "Gil", "maria@hotel.example", null,
                        EstadoUsuario.ACTIVO),
                true);
        when(servicio.crearReserva(any(), eq(2L))).thenReturn(dto);

        String cuerpoReserva = """
                {
                  "tipoHabitacionId": 2,
                  "entrada": "2027-06-28",
                  "salida": "2027-07-02",
                  "personas": 2,
                  "cliente": { "nombre": "Ana", "apellidos": "Pérez", "email": "ana@example.com" },
                  "enviarCorreo": false
                }
                """;
        mvc.perform(post("/api/v1/recepcion/reservas")
                .with(jwt().jwt(j -> j.subject("2").claim("rol", "RECEPCION")).authorities(Roles.autoridades(Rol.RECEPCION)))
                .contentType(MediaType.APPLICATION_JSON).content(cuerpoReserva))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reserva.localizador").value("IMP-2612-7KQ4ZP"))
                .andExpect(jsonPath("$.clienteNuevo").value(true));

        BloqueoDto bloqueo = new BloqueoDto(99L, 10L, TipoEspacio.HABITACION, "Habitación 204",
                OffsetDateTime.parse("2027-07-10T15:00:00+02:00"), OffsetDateTime.parse("2027-07-12T12:00:00+02:00"),
                "Pintura", 2L, "María Gil", ahora, null);
        when(servicio.crearBloqueo(any(), eq(2L))).thenReturn(bloqueo);

        mvc.perform(post("/api/v1/recepcion/bloqueos")
                .with(jwt().jwt(j -> j.subject("2").claim("rol", "RECEPCION")).authorities(Roles.autoridades(Rol.RECEPCION)))
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {
                          "espacioId": 10,
                          "desde": "2027-07-10T15:00:00+02:00",
                          "hasta": "2027-07-12T12:00:00+02:00",
                          "motivo": "Pintura"
                        }
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(99));

        mvc.perform(delete("/api/v1/recepcion/bloqueos/99")
                .with(jwt().jwt(j -> j.subject("2").claim("rol", "WEBMASTER")).authorities(Roles.autoridades(Rol.WEBMASTER))))
                .andExpect(status().isNoContent());
        verify(servicio).desbloquear(99L);
    }

    @Test
    void bloqueoConReservasSolapadasDevuelve409ConReservasAfectadas() throws Exception {
        when(servicio.crearBloqueo(any(), eq(2L))).thenThrow(new BloqueoConflictoException(
                "No se puede bloquear el espacio.",
                List.of(new BloqueoConflictoException.ReservaAfectada("IMP-2612-AAA111", EstadoReserva.CONFIRMADA,
                        OffsetDateTime.parse("2027-07-10T15:00:00+02:00"),
                        OffsetDateTime.parse("2027-07-12T12:00:00+02:00"), "Lucía Martínez"))));

        mvc.perform(post("/api/v1/recepcion/bloqueos")
                .with(jwt().jwt(j -> j.subject("2").claim("rol", "RECEPCION")).authorities(Roles.autoridades(Rol.RECEPCION)))
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {
                          "espacioId": 10,
                          "desde": "2027-07-10T15:00:00+02:00",
                          "hasta": "2027-07-12T12:00:00+02:00",
                          "motivo": "Pintura"
                        }
                        """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.reservasAfectadas[0].localizador").value("IMP-2612-AAA111"));
    }
}
