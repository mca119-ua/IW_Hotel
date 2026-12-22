package es.ua.iw.hotel.pagos;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * TPVV «Pasa la Pasta» (PLP), del grupo G05: https://pasalapasta.spaincentral.cloudapp.azure.com/docs.html.
 * El cobro responde al momento. Las devoluciones tienen dos pasos: pedirla y aceptarla como comercio.
 */
class TpvvPlp implements Tpvv {

    /** Los tokens que terminan asi se rechazan; cualquier otro se aprueba. */
    private static final String TOKEN_RECHAZADO = "tok_4242424242424242";
    /** No se envia el nombre del cliente: el TPVV no lo necesita. */
    private static final String TITULAR = "Cliente de Hotel Imperial";
    private static final Duration MARGEN_TOKEN = Duration.ofMinutes(2);

    private final RestClient http;
    private final String usuario;
    private final String password;

    private String token;
    private Instant tokenHasta = Instant.EPOCH;

    TpvvPlp(RestClient http, String usuario, String password) {
        this.http = http;
        this.usuario = usuario;
        this.password = password;
    }

    @Override
    public boolean disponible() {
        return true;
    }

    @Override
    public boolean simulado() {
        return false;
    }

    @Override
    public Cobro cobrar(String factura, BigDecimal importe, TarjetaPrueba tarjeta) {
        String tarjetaToken = tarjeta == TarjetaPrueba.RECHAZADA ? TOKEN_RECHAZADO
                : "tok_" + UUID.randomUUID().toString().replace("-", "") + "a";
        Map<String, Object> cuerpo = Map.of("total_amount", importe.setScale(2, RoundingMode.HALF_UP),
                "currency", "EUR", "payment_method", "card", "invoice", factura,
                "payment_data", Map.of("card_token", tarjetaToken, "holder", TITULAR));
        RuntimeException causa = null;
        try {
            RespuestaCobro r = conSesion(t -> http.post().uri("/pay").headers(h -> h.setBearerAuth(t))
                    .contentType(MediaType.APPLICATION_JSON).body(cuerpo).retrieve().body(RespuestaCobro.class));
            if (r != null && "approved".equals(r.estado()) && r.transaccion() != null) {
                return new Cobro(true, r.transaccion());
            }
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == HttpStatus.UNPROCESSABLE_CONTENT.value()) {
                return new Cobro(false, null);
            }
            causa = e;
        } catch (RestClientException e) {
            causa = e;
        }
        // Factura repetida, error interno o respuesta perdida: puede que el cobro exista
        RuntimeException error = causa;
        return buscarCobro(factura).orElseThrow(() -> new TpvvException("No hemos podido confirmar el pago con la "
                + "pasarela. Inténtalo de nuevo: si ya se había cobrado, no se cobrará otra vez.", error));
    }

    @Override
    public Optional<Cobro> buscarCobro(String factura) {
        return lista("/payments", new ParameterizedTypeReference<List<PagoPlp>>() {
        }).stream()
                .filter(p -> factura.equals(p.factura()) && !"pending".equals(p.estado()))
                .findFirst()
                .map(p -> "rejected".equals(p.estado()) ? new Cobro(false, null) : new Cobro(true, p.transaccion()));
    }

    @Override
    public String pedirDevolucion(String transaccion, BigDecimal importe, String motivo) {
        try {
            SolicitudDevolucion r = conSesion(t -> http.post()
                    .uri(u -> u.path("/refunds/request").queryParam("transaction_id", "{transaccion}")
                            .queryParam("amount", importe.setScale(2, RoundingMode.HALF_UP).toPlainString())
                            .queryParam("reason", "{motivo}").build(transaccion, motivo))
                    .headers(h -> h.setBearerAuth(t)).retrieve().body(SolicitudDevolucion.class));
            if (r != null && r.id() != null) {
                return r.id();
            }
            throw new TpvvException("El TPVV no ha dado el identificador de la devolución.");
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() != HttpStatus.CONFLICT.value()) {
                throw error("pedir la devolución", e);
            }
            // Ya hay una pendiente: es la nuestra si se corto la respuesta al pedirla
            return devoluciones().stream()
                    .filter(d -> transaccion.equals(d.transaccion()) && "pending".equals(d.estado())
                            && d.importe() != null && d.importe().compareTo(importe) == 0)
                    .findFirst().map(DevolucionPlp::id)
                    .orElseThrow(() -> new TpvvException(
                            "El TPVV tiene otra devolución pendiente de la transacción " + transaccion + "."));
        } catch (RestClientException e) {
            throw error("pedir la devolución", e);
        }
    }

    @Override
    public boolean completarDevolucion(String solicitud) {
        try {
            conSesion(t -> http.post().uri(u -> u.path("/refunds/accept").queryParam("id", "{id}").build(solicitud))
                    .headers(h -> h.setBearerAuth(t)).retrieve().toBodilessEntity());
            return true;
        } catch (RestClientException e) {
            // Puede estar ya resuelta, por un intento anterior o desde la web del TPVV
            String estado = devoluciones().stream().filter(d -> solicitud.equals(d.id())).findFirst()
                    .map(DevolucionPlp::estado).orElse("");
            return switch (estado) {
                case "accepted" -> true;
                case "rejected" -> false;
                default -> throw error("aceptar la devolución", e);
            };
        }
    }

    private List<DevolucionPlp> devoluciones() {
        return lista("/refunds", new ParameterizedTypeReference<List<DevolucionPlp>>() {
        });
    }

    private <T> List<T> lista(String ruta, ParameterizedTypeReference<List<T>> tipo) {
        try {
            List<T> r = conSesion(t -> http.get().uri(ruta).headers(h -> h.setBearerAuth(t)).retrieve().body(tipo));
            return r == null ? List.of() : r;
        } catch (RestClientException e) {
            throw error("consultar los movimientos", e);
        }
    }

    // ───────────── Sesion ─────────────

    /** Un 401 significa que no se ha hecho nada: se puede repetir con un token nuevo. */
    private <T> T conSesion(Function<String, T> llamada) {
        try {
            return llamada.apply(token(false));
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() != HttpStatus.UNAUTHORIZED.value()) {
                throw e;
            }
            return llamada.apply(token(true));
        }
    }

    /** El TPVV reutiliza el token hasta que caduca, asi que puede durar menos de lo que dice (da 401). */
    private synchronized String token(boolean renovar) {
        if (renovar || Instant.now().isAfter(tokenHasta)) {
            try {
                SesionPlp s = http.post().uri(u -> u.path("/login").queryParam("user", "{usuario}").build(usuario))
                        .contentType(MediaType.APPLICATION_JSON).body(Map.of("password", password))
                        .retrieve().body(SesionPlp.class);
                if (s == null || s.token() == null) {
                    throw new TpvvException("El TPVV no ha dado un token de sesión.");
                }
                token = s.token();
                tokenHasta = Instant.now().plusSeconds(s.segundos()).minus(MARGEN_TOKEN);
            } catch (RestClientException e) {
                throw error("iniciar sesión", e);
            }
        }
        return token;
    }

    private static TpvvException error(String accion, RestClientException e) {
        return new TpvvException("La pasarela de pago ha fallado al " + accion
                + ". Inténtalo de nuevo en unos minutos.", e);
    }

    // ───────────── Respuestas del TPVV ─────────────

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SesionPlp(String token, @JsonProperty("expires_in") long segundos) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record RespuestaCobro(@JsonProperty("transaction_id") String transaccion, @JsonProperty("status") String estado) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PagoPlp(@JsonProperty("transaction_id") String transaccion, @JsonProperty("invoice") String factura,
            @JsonProperty("status") String estado) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SolicitudDevolucion(@JsonProperty("request_id") String id) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record DevolucionPlp(String id, @JsonProperty("transaction_id") String transaccion,
            @JsonProperty("amount") BigDecimal importe, @JsonProperty("status") String estado) {
    }
}
