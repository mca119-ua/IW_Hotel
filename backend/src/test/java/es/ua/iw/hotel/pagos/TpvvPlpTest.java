package es.ua.iw.hotel.pagos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;
import java.net.SocketTimeoutException;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import es.ua.iw.hotel.pagos.Tpvv.Cobro;

/** Llamadas al TPVV «Pasa la Pasta» segun su documentacion, con las respuestas simuladas (#63). */
class TpvvPlpTest {

    private static final String API = "https://tpvv.example/api";
    private static final BigDecimal IMPORTE = new BigDecimal("387.5");

    private final RestClient.Builder cliente = RestClient.builder().baseUrl(API);
    private final MockRestServiceServer servidor = MockRestServiceServer.bindTo(cliente).build();
    private final TpvvPlp tpvv = new TpvvPlp(cliente.build(), "comercio", "secreto");

    @AfterEach
    void todasLasLlamadasEsperadas() {
        servidor.verify();
    }

    @Test
    void cobraConLaSesionYSinDatosDelClienteNiDeLaTarjeta() {
        login("t1");
        servidor.expect(once(), requestTo(API + "/pay")).andExpect(header("Authorization", "Bearer t1"))
                .andExpect(jsonPath("$.total_amount").value(387.5)).andExpect(jsonPath("$.currency").value("EUR"))
                .andExpect(jsonPath("$.payment_method").value("card"))
                .andExpect(jsonPath("$.invoice").value("IMP-1-1"))
                .andExpect(jsonPath("$.payment_data.card_token", Matchers.startsWith("tok_")))
                .andExpect(jsonPath("$.payment_data.holder").value("Cliente de Hotel Imperial"))
                .andRespond(withSuccess("{\"transaction_id\":\"txn\",\"status\":\"approved\",\"balance\":1}",
                        MediaType.APPLICATION_JSON));
        servidor.expect(once(), requestTo(API + "/pay"))
                .andExpect(jsonPath("$.payment_data.card_token").value("tok_4242424242424242"))
                .andRespond(withStatus(HttpStatus.UNPROCESSABLE_CONTENT));

        assertThat(tpvv.cobrar("IMP-1-1", IMPORTE, TarjetaPrueba.ACEPTADA)).isEqualTo(new Cobro(true, "txn"));
        assertThat(tpvv.cobrar("IMP-1-2", IMPORTE, TarjetaPrueba.RECHAZADA)).isEqualTo(new Cobro(false, null));
    }

    @Test
    void siLaSesionHaCaducadoEntraOtraVezYRepite() {
        login("viejo");
        servidor.expect(once(), requestTo(API + "/pay")).andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        login("nuevo");
        servidor.expect(once(), requestTo(API + "/pay")).andExpect(header("Authorization", "Bearer nuevo"))
                .andRespond(withSuccess("{\"transaction_id\":\"txn\",\"status\":\"approved\"}",
                        MediaType.APPLICATION_JSON));

        assertThat(tpvv.cobrar("IMP-1-1", IMPORTE, TarjetaPrueba.ACEPTADA).aprobado()).isTrue();
    }

    @Test
    void siSePierdeLaRespuestaOSeRepiteLaFacturaBuscaElCobro() {
        login("t");
        servidor.expect(once(), requestTo(API + "/pay")).andRespond(withException(new SocketTimeoutException()));
        pagos("[{\"transaction_id\":\"otro\",\"invoice\":\"X\",\"status\":\"approved\"},"
                + "{\"transaction_id\":\"txn\",\"invoice\":\"IMP-1-1\",\"status\":\"approved\"}]");
        servidor.expect(once(), requestTo(API + "/pay")).andRespond(withStatus(HttpStatus.BAD_REQUEST));
        pagos("[{\"transaction_id\":\"txn\",\"invoice\":\"IMP-1-2\",\"status\":\"rejected\"}]");
        servidor.expect(once(), requestTo(API + "/pay")).andRespond(withServerError());
        pagos("[]");

        assertThat(tpvv.cobrar("IMP-1-1", IMPORTE, TarjetaPrueba.ACEPTADA)).isEqualTo(new Cobro(true, "txn"));
        assertThat(tpvv.cobrar("IMP-1-2", IMPORTE, TarjetaPrueba.ACEPTADA).aprobado()).isFalse();
        assertThatThrownBy(() -> tpvv.cobrar("IMP-1-3", IMPORTE, TarjetaPrueba.ACEPTADA))
                .isInstanceOf(TpvvException.class).hasMessageContaining("no se cobrará otra vez");
    }

    @Test
    void conLasCredencialesMalFalla() {
        servidor.expect(once(), requestTo(API + "/login?user=comercio")).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatThrownBy(() -> tpvv.buscarCobro("IMP-1-1")).isInstanceOf(TpvvException.class)
                .hasMessageContaining("iniciar sesión");
    }

    @Test
    void pideYAceptaUnaDevolucionParcial() {
        login("t");
        servidor.expect(once(), requestTo(Matchers.startsWith(API + "/refunds/request?")))
                .andExpect(queryParam("transaction_id", "txn")).andExpect(queryParam("amount", "387.50"))
                .andExpect(queryParam("reason", "Reserva%20IMP-1"))
                .andRespond(withStatus(HttpStatus.ACCEPTED).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"request_id\":\"req\",\"status\":\"pending\"}"));
        servidor.expect(once(), requestTo(API + "/refunds/accept?id=req")).andRespond(withSuccess());

        assertThat(tpvv.pedirDevolucion("txn", IMPORTE, "Reserva IMP-1")).isEqualTo("req");
        assertThat(tpvv.completarDevolucion("req")).isTrue();
    }

    @Test
    void repetirUnaDevolucionNoLaDuplica() {
        login("t");
        servidor.expect(once(), requestTo(Matchers.startsWith(API + "/refunds/request?")))
                .andRespond(withStatus(HttpStatus.CONFLICT));
        devoluciones("pending");
        servidor.expect(once(), requestTo(API + "/refunds/accept?id=req")).andRespond(withStatus(HttpStatus.BAD_REQUEST));
        devoluciones("accepted");
        servidor.expect(once(), requestTo(API + "/refunds/accept?id=req")).andRespond(withStatus(HttpStatus.BAD_REQUEST));
        devoluciones("rejected");
        servidor.expect(once(), requestTo(API + "/refunds/accept?id=req")).andRespond(withStatus(HttpStatus.BAD_REQUEST));
        devoluciones("pending");

        assertThat(tpvv.pedirDevolucion("txn", IMPORTE, "x")).isEqualTo("req");
        assertThat(tpvv.completarDevolucion("req")).isTrue();
        assertThat(tpvv.completarDevolucion("req")).isFalse();
        assertThatThrownBy(() -> tpvv.completarDevolucion("req")).isInstanceOf(TpvvException.class);
    }

    private void login(String token) {
        servidor.expect(once(), requestTo(API + "/login?user=comercio"))
                .andExpect(content().json("{\"password\":\"secreto\"}"))
                .andRespond(withSuccess("{\"token\":\"" + token + "\",\"expires_in\":3600,\"user\":{}}",
                        MediaType.APPLICATION_JSON));
    }

    private void pagos(String json) {
        servidor.expect(once(), requestTo(API + "/payments")).andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
    }

    private void devoluciones(String estado) {
        servidor.expect(once(), requestTo(API + "/refunds")).andRespond(withSuccess("[{\"id\":\"req\","
                + "\"transaction_id\":\"txn\",\"amount\":387.5,\"status\":\"" + estado + "\"}]",
                MediaType.APPLICATION_JSON));
    }
}
