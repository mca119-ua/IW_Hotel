package es.ua.iw.hotel.pagos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import es.ua.iw.hotel.comun.ConflictoException;
import es.ua.iw.hotel.comun.RecursoNoEncontradoException;
import es.ua.iw.hotel.correo.ServicioCorreo;
import es.ua.iw.hotel.modelo.EstadoPago;
import es.ua.iw.hotel.modelo.EstadoReserva;
import es.ua.iw.hotel.modelo.MetodoPago;
import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.pagos.Tpvv.Cobro;
import es.ua.iw.hotel.recepcion.RecepcionPanelService;
import es.ua.iw.hotel.reservas.ReservaService;
import es.ua.iw.hotel.reservas.dto.ModificacionPeticion;
import es.ua.iw.hotel.reservas.dto.ReservaDto;
import es.ua.iw.hotel.reservas.dto.ReservaPeticion;
import es.ua.iw.hotel.seguridad.Roles;

/**
 * Pago con tarjeta de principio a fin sobre PostgreSQL, con el TPVV simulado (#63): retencion, cobro,
 * rechazo, caducidad, respuestas perdidas y devoluciones. Necesita Docker; sin el, se omite.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = { "spring.mail.host=", "spring.mail.port=", "hotel.pagos.revision-caducidad=PT24H",
        "spring.flyway.locations=classpath:db/migration,classpath:db/catalogo,classpath:db/seed" })
@AutoConfigureMockMvc
class PagoTarjetaTest {

    @Container
    private static final PostgreSQLContainer BD = new PostgreSQLContainer("postgres:17");

    @DynamicPropertySource
    static void baseDeDatos(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", BD::getJdbcUrl);
        r.add("spring.datasource.username", BD::getUsername);
        r.add("spring.datasource.password", BD::getPassword);
    }

    private static final AtomicInteger SEMANA = new AtomicInteger();

    @MockitoBean
    private Tpvv tpvv;
    @MockitoBean
    private ServicioCorreo correo;
    @Autowired
    private PagoTarjetaService pagos;
    @Autowired
    private TramiteDevoluciones devoluciones;
    @Autowired
    private CaducidadPagos caducidad;
    @Autowired
    private ReservaService reservas;
    @Autowired
    private RecepcionPanelService recepcion;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private MockMvc mvc;

    private Long lucia;
    private LocalDate entrada;

    @BeforeEach
    void preparar() {
        lucia = jdbc.queryForObject("SELECT id FROM usuario WHERE email = 'lucia.martinez@example.com'", Long.class);
        entrada = LocalDate.now().plusDays(60 + 7L * SEMANA.getAndIncrement());
        when(tpvv.disponible()).thenReturn(true);
        when(tpvv.pedirDevolucion(anyString(), any(), anyString())).thenReturn("req");
        when(tpvv.completarDevolucion("req")).thenReturn(true);
    }

    @Test
    void retieneElEspacioYAlPagarQuedaConfirmadaConSuCorreo() {
        ReservaDto r = reservar();
        assertThat(r.estado()).isEqualTo(EstadoReserva.PENDIENTE_PAGO);
        assertThat(r.pago().metodo()).isEqualTo(MetodoPago.TARJETA_TPVV);
        assertThat(r.pago().caducaEn()).isEqualTo(r.creadaEn().plusMinutes(10));
        verify(correo, never()).enviarConfirmacionReserva(any(), any(), any());

        when(tpvv.cobrar(eq(r.localizador() + "-1"), any(), eq(TarjetaPrueba.ACEPTADA))).thenReturn(new Cobro(true, "txn"));
        ReservaDto pagada = pagar(r, TarjetaPrueba.ACEPTADA);

        assertThat(pagada.estado()).isEqualTo(EstadoReserva.CONFIRMADA);
        assertThat(pagada.pago().estado()).isEqualTo(EstadoPago.PAGADO);
        assertThat(pagada.pago().pagado()).isEqualByComparingTo(r.total());
        assertThat(pagada.pago().caducaEn()).isNull();
        verify(correo).enviarConfirmacionReserva(any(), any(), any());
        // Pulsar otra vez no vuelve a cobrar
        assertThat(pagar(r, TarjetaPrueba.ACEPTADA).estado()).isEqualTo(EstadoReserva.CONFIRMADA);
        verify(tpvv).cobrar(any(), any(), any());
    }

    @Test
    void siSeRechazaSePuedeReintentarConOtraFactura() {
        ReservaDto r = reservar();
        when(tpvv.cobrar(eq(r.localizador() + "-1"), any(), any())).thenReturn(new Cobro(false, null));
        when(tpvv.cobrar(eq(r.localizador() + "-2"), any(), any())).thenReturn(new Cobro(true, "txn2"));

        ReservaDto rechazada = pagar(r, TarjetaPrueba.RECHAZADA);
        assertThat(rechazada.estado()).isEqualTo(EstadoReserva.PENDIENTE_PAGO);
        assertThat(rechazada.pago().estado()).isEqualTo(EstadoPago.RECHAZADO);
        assertThat(pagar(r, TarjetaPrueba.ACEPTADA).estado()).isEqualTo(EstadoReserva.CONFIRMADA);
    }

    @Test
    void siNoSePagaATiempoSeCancelaYSeLiberaElEspacio() {
        ReservaDto r = reservar();
        caducar(r);
        assertThatThrownBy(() -> pagar(r, TarjetaPrueba.ACEPTADA)).isInstanceOf(ConflictoException.class)
                .hasMessageContaining("plazo");

        caducidad.cancelarCaducados();

        ReservaDto c = consultar(r);
        assertThat(c.estado()).isEqualTo(EstadoReserva.CANCELADA);
        assertThat(c.pago().estado()).isEqualTo(EstadoPago.CANCELADO);
        verify(tpvv, never()).cobrar(any(), any(), any());
    }

    @Test
    void siElTpvvNoRespondeSeRepiteLaMismaFacturaYDespuesSeAverigua() {
        ReservaDto r = reservar();
        String factura = r.localizador() + "-1";
        when(tpvv.cobrar(eq(factura), any(), any())).thenThrow(new TpvvException("sin respuesta"));
        assertThatThrownBy(() -> pagar(r, TarjetaPrueba.ACEPTADA)).isInstanceOf(TpvvException.class);
        assertThatThrownBy(() -> pagar(r, TarjetaPrueba.ACEPTADA)).isInstanceOf(TpvvException.class);
        assertThat(consultar(r).estado()).isEqualTo(EstadoReserva.PENDIENTE_PAGO);

        when(tpvv.buscarCobro(factura)).thenReturn(Optional.of(new Cobro(true, "txn")));
        pagos.resolverDudosos();
        assertThat(consultar(r).estado()).isEqualTo(EstadoReserva.CONFIRMADA);
    }

    @Test
    void siSeCobroDespuesDeCaducarSeDevuelve() {
        ReservaDto r = reservar();
        when(tpvv.cobrar(any(), any(), any())).thenThrow(new TpvvException("sin respuesta"));
        assertThatThrownBy(() -> pagar(r, TarjetaPrueba.ACEPTADA)).isInstanceOf(TpvvException.class);
        caducar(r);
        caducidad.cancelarCaducados();
        assertThat(consultar(r).estado()).isEqualTo(EstadoReserva.CANCELADA);
        assertThat(consultar(r).pago().estado()).as("aun no se sabe si se cobro").isEqualTo(EstadoPago.PENDIENTE);

        when(tpvv.buscarCobro(r.localizador() + "-1")).thenReturn(Optional.of(new Cobro(true, "tarde")));
        pagos.resolverDudosos();
        devoluciones.tramitar();

        verify(tpvv).pedirDevolucion(eq("tarde"), any(), anyString());
        assertThat(consultar(r).pago().estado()).isEqualTo(EstadoPago.REEMBOLSADO);
        verify(correo, never()).enviarConfirmacionReserva(any(), any(), any());
    }

    @Test
    void siNoLlegoACobrarseQuedaCancelado() {
        ReservaDto r = reservar();
        when(tpvv.cobrar(any(), any(), any())).thenThrow(new TpvvException("sin respuesta"));
        assertThatThrownBy(() -> pagar(r, TarjetaPrueba.ACEPTADA)).isInstanceOf(TpvvException.class);
        ReservaDto cancelada = reservas.cancelar(r.localizador(), lucia, false);
        assertThat(cancelada.estado()).isEqualTo(EstadoReserva.CANCELADA);
        verify(correo, never()).enviarCancelacionReserva(any(), any(), any());

        pagos.resolverDudosos();
        assertThat(consultar(r).pago().estado()).isEqualTo(EstadoPago.PENDIENTE);
        caducar(r);
        pagos.resolverDudosos();
        assertThat(consultar(r).pago().estado()).isEqualTo(EstadoPago.CANCELADO);
    }

    @Test
    void cambiarFechasDevuelveUnaParteYCancelarElResto() {
        ReservaDto r = pagada();

        var m = reservas.modificar(r.localizador(), lucia, false,
                new ModificacionPeticion(entrada, entrada.plusDays(1), null, null, null, null), false);
        assertThat(m.aDevolver()).isPositive();
        verify(tpvv, timeout(5000)).pedirDevolucion(eq("txn"), eq(m.aDevolver()), anyString());
        devoluciones.tramitar(); // espera a que acabe la que va en segundo plano
        assertThat(consultar(r).pago().devuelto()).isEqualByComparingTo(m.aDevolver());
        assertThat(consultar(r).pago().estado()).isEqualTo(EstadoPago.PAGADO);

        reservas.cancelar(r.localizador(), lucia, false);
        verify(tpvv, timeout(5000)).pedirDevolucion(eq("txn"), eq(m.totalNuevo()), anyString());
        devoluciones.tramitar();
        assertThat(consultar(r).pago().estado()).isEqualTo(EstadoPago.REEMBOLSADO);
        assertThat(consultar(r).pago().devuelto()).isEqualByComparingTo(r.total());
    }

    @Test
    void siElTpvvFallaNoSeDaPorDevueltoYSeReintenta() {
        ReservaDto r = pagada();
        when(tpvv.completarDevolucion("req")).thenThrow(new TpvvException("caído"));

        reservas.cancelar(r.localizador(), lucia, false);
        verify(tpvv, timeout(5000)).completarDevolucion("req");
        ReservaDto c = consultar(r);
        assertThat(c.pago().estado()).isEqualTo(EstadoPago.PAGADO);
        assertThat(c.pago().enDevolucion()).isEqualByComparingTo(r.total());
        assertThat(c.pago().devuelto()).isEqualByComparingTo(BigDecimal.ZERO);

        doReturn(true).when(tpvv).completarDevolucion("req");
        devoluciones.tramitar();
        devoluciones.tramitar();
        assertThat(consultar(r).pago().estado()).isEqualTo(EstadoPago.REEMBOLSADO);
        verify(tpvv).pedirDevolucion(anyString(), any(), anyString()); // se pide una sola vez
    }

    @Test
    void recepcionNoCobraUnaReservaQueSeEstaPagandoYSoloPagaSuCliente() {
        ReservaDto r = reservar();
        assertThatThrownBy(() -> recepcion.registrarCobro(r.localizador(), null)).isInstanceOf(ConflictoException.class);
        assertThatThrownBy(() -> pagos.pagar(r.localizador(), lucia + 1000, false, TarjetaPrueba.ACEPTADA))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void laApiExigeSesionYUnaTarjetaValidaYAvisaSiElTpvvNoResponde() throws Exception {
        ReservaDto r = reservar();
        String ruta = "/api/v1/reservas/" + r.localizador() + "/pago";
        String cuerpo = "{\"tarjeta\":\"ACEPTADA\"}";
        when(tpvv.cobrar(any(), any(), any())).thenThrow(new TpvvException("sin respuesta"));
        var token = jwt().jwt(j -> j.subject(String.valueOf(lucia)).claim("rol", "CLIENTE"))
                .authorities(Roles.autoridades(Rol.CLIENTE));

        mvc.perform(get("/api/v1/pagos/tarjeta")).andExpect(status().isOk())
                .andExpect(jsonPath("$.disponible").value(true)).andExpect(jsonPath("$.minutosParaPagar").value(10));
        mvc.perform(post(ruta).contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(ruta).with(token).contentType(MediaType.APPLICATION_JSON).content("{\"tarjeta\":\"4111\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post(ruta).with(token).contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.detail").value("sin respuesta"));
    }

    private ReservaDto pagada() {
        ReservaDto r = reservar();
        when(tpvv.cobrar(any(), any(), any())).thenReturn(new Cobro(true, "txn"));
        return pagar(r, TarjetaPrueba.ACEPTADA);
    }

    /** Tres noches; cada prueba, en una semana distinta. */
    private ReservaDto reservar() {
        Long tipo = jdbc.queryForObject("SELECT min(tipo_id) FROM habitacion", Long.class);
        return reservas.crear(new ReservaPeticion(tipo, null, entrada, entrada.plusDays(3), null, null, null, null, 1,
                List.of(), MetodoPago.TARJETA_TPVV), lucia);
    }

    private ReservaDto pagar(ReservaDto r, TarjetaPrueba tarjeta) {
        return pagos.pagar(r.localizador(), lucia, false, tarjeta);
    }

    private ReservaDto consultar(ReservaDto r) {
        return reservas.consultar(r.localizador(), lucia, false);
    }

    private void caducar(ReservaDto r) {
        jdbc.update("UPDATE reserva SET retenida_hasta = now() - INTERVAL '5 minutes' WHERE localizador = ? "
                + "AND retenida_hasta IS NOT NULL", r.localizador());
        jdbc.update("UPDATE pago SET caduca_en = now() - INTERVAL '5 minutes' WHERE reserva_id = "
                + "(SELECT id FROM reserva WHERE localizador = ?)", r.localizador());
    }
}
