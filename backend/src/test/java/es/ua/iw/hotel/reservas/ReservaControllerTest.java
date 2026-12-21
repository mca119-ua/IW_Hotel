package es.ua.iw.hotel.reservas;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import es.ua.iw.hotel.comun.ConflictoException;
import es.ua.iw.hotel.comun.RecursoNoEncontradoException;
import es.ua.iw.hotel.comun.ReglaNegocioException;
import es.ua.iw.hotel.modelo.EstadoPago;
import es.ua.iw.hotel.modelo.EstadoReserva;
import es.ua.iw.hotel.modelo.MetodoPago;
import es.ua.iw.hotel.modelo.OrigenReserva;
import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.modelo.TipoEspacio;
import es.ua.iw.hotel.reservas.dto.ReservaDto;
import es.ua.iw.hotel.reservas.dto.ReservaPeticion;
import es.ua.iw.hotel.seguridad.Roles;
import es.ua.iw.hotel.seguridad.SeguridadConfig;
import es.ua.iw.hotel.seguridad.SesionService;

/** Endpoints de reservas: sesion obligatoria, validacion de la peticion y codigos de error. */
@WebMvcTest(ReservaController.class)
@Import(SeguridadConfig.class)
class ReservaControllerTest {

    private static final String HABITACION = """
            {"tipoHabitacionId":2,"entrada":"2027-06-29","salida":"2027-07-02","personas":2,"suplementos":[2]}""";

    private static final ReservaDto RESERVA = new ReservaDto("IMP-2612-7KQ4ZP", EstadoReserva.CONFIRMADA,
            OrigenReserva.WEB, new ReservaDto.EspacioReservado(TipoEspacio.HABITACION, 11L, "Habitación 102", 2L,
                    "Doble superior"),
            OffsetDateTime.parse("2027-06-29T15:00:00+02:00"), OffsetDateTime.parse("2027-07-02T12:00:00+02:00"), 3,
            null, null, 2, new BigDecimal("315.00"), List.of(), new BigDecimal("387.00"),
            new ReservaDto.PagoReserva(MetodoPago.EN_HOTEL, EstadoPago.PENDIENTE, new BigDecimal("387.00"),
                    new BigDecimal("0.00"), new BigDecimal("387.00"), new BigDecimal("0.00"),
                    new BigDecimal("0.00"), null),
            OffsetDateTime.parse("2027-06-27T15:00:00+02:00"), true, OffsetDateTime.parse("2026-12-08T11:00:00+01:00"),
            null, null, null);

    @Autowired
    private MockMvc mvc;

    /** La configuracion de seguridad valida la sesion de cada token (#9). */
    @MockitoBean
    private SesionService sesiones;

    @MockitoBean
    private ReservaService servicio;

    private static JwtRequestPostProcessor token(Rol rol, long id) {
        return jwt().jwt(j -> j.subject(String.valueOf(id)).claim("rol", rol.name())).authorities(Roles.autoridades(rol));
    }

    @Test
    void reservarSinSesionDevuelve401() throws Exception {
        mvc.perform(post("/api/v1/reservas").contentType(MediaType.APPLICATION_JSON).content(HABITACION))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/reservas/IMP-2612-7KQ4ZP")).andExpect(status().isUnauthorized());
    }

    /** Desde el navegador, cambiar las fechas es un PATCH con origen: CORS tiene que admitirlo (#77). */
    @Test
    void otrasWebsPuedenUsarPatch() throws Exception {
        mvc.perform(options("/api/v1/mis-reservas/IMP-2612-7KQ4ZP").header("Origin", "https://web.example")
                .header("Access-Control-Request-Method", "PATCH"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Methods", containsString("PATCH")));
    }

    @Test
    void unClienteReservaYRecibeElLocalizador() throws Exception {
        when(servicio.crear(any(ReservaPeticion.class), eq(7L))).thenReturn(RESERVA);

        mvc.perform(post("/api/v1/reservas").with(token(Rol.CLIENTE, 7)).contentType(MediaType.APPLICATION_JSON)
                .content(HABITACION))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/reservas/IMP-2612-7KQ4ZP"))
                .andExpect(jsonPath("$.localizador").value("IMP-2612-7KQ4ZP"))
                .andExpect(jsonPath("$.total").value(387.00))
                .andExpect(jsonPath("$.pago.metodo").value("EN_HOTEL"))
                .andExpect(jsonPath("$.cancelableHasta").value("2027-06-27T15:00:00+02:00"));
    }

    @Test
    void elWebmasterTambienPuedeReservar() throws Exception {
        when(servicio.crear(any(ReservaPeticion.class), eq(1L))).thenReturn(RESERVA);

        mvc.perform(post("/api/v1/reservas").with(token(Rol.WEBMASTER, 1)).contentType(MediaType.APPLICATION_JSON)
                .content(HABITACION))
                .andExpect(status().isCreated());
    }

    @Test
    void sinEspacioOConLosDosDevuelve400() throws Exception {
        mvc.perform(post("/api/v1/reservas").with(token(Rol.CLIENTE, 7)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"entrada\":\"2027-06-29\",\"salida\":\"2027-07-02\",\"personas\":2}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[?(@.campo == 'espacio')]").exists());
        mvc.perform(post("/api/v1/reservas").with(token(Rol.CLIENTE, 7)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"tipoHabitacionId\":2,\"salaId\":30,\"entrada\":\"2027-06-29\",\"salida\":\"2027-07-02\","
                        + "\"personas\":2}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[?(@.campo == 'espacio')]").exists());
    }

    @Test
    void sinFechasNiPersonasDevuelve400() throws Exception {
        mvc.perform(post("/api/v1/reservas").with(token(Rol.CLIENTE, 7)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"tipoHabitacionId\":2}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[?(@.campo == 'fechas')]").exists())
                .andExpect(jsonPath("$.errores[?(@.campo == 'personas')]").exists());
    }

    @Test
    void losErroresDelServicioTienenSuCodigo() throws Exception {
        when(servicio.crear(any(ReservaPeticion.class), eq(7L)))
                .thenThrow(new ConflictoException("Ya no quedan habitaciones libres"))
                .thenThrow(new ReglaNegocioException("La sala tiene un aforo de 40 personas."))
                .thenThrow(new RecursoNoEncontradoException("Tipo de habitación", 99));

        for (int codigo : new int[] { 409, 422, 404 }) {
            mvc.perform(post("/api/v1/reservas").with(token(Rol.CLIENTE, 7)).contentType(MediaType.APPLICATION_JSON)
                    .content(HABITACION))
                    .andExpect(status().is(codigo))
                    .andExpect(jsonPath("$.detail").exists());
        }
    }

    @Test
    void consultarPasaSiEsPersonal() throws Exception {
        when(servicio.consultar("IMP-2612-7KQ4ZP", 7L, false)).thenReturn(RESERVA);
        when(servicio.consultar("IMP-2612-7KQ4ZP", 3L, true)).thenReturn(RESERVA);

        mvc.perform(get("/api/v1/reservas/IMP-2612-7KQ4ZP").with(token(Rol.CLIENTE, 7)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.espacio.nombre").value("Habitación 102"));
        mvc.perform(get("/api/v1/reservas/IMP-2612-7KQ4ZP").with(token(Rol.RECEPCION, 3)))
                .andExpect(status().isOk());

        verify(servicio).consultar("IMP-2612-7KQ4ZP", 3L, true);
    }

    @Test
    void cancelarDevuelveLaReservaCancelada() throws Exception {
        when(servicio.cancelar("IMP-2612-7KQ4ZP", 7L, false)).thenReturn(RESERVA);

        mvc.perform(post("/api/v1/reservas/IMP-2612-7KQ4ZP/cancelar").with(token(Rol.CLIENTE, 7)))
                .andExpect(status().isOk());
        verify(servicio).cancelar("IMP-2612-7KQ4ZP", 7L, false);
    }
}
