package es.ua.iw.hotel.pagos;

import java.net.http.HttpClient;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** Elige el TPVV: el real si hay URL y credenciales; si no, el simulado (solo en desarrollo) o ninguno. */
@Configuration
public class TpvvConfig {

    private static final Logger LOG = LoggerFactory.getLogger(TpvvConfig.class);

    @Bean
    Tpvv tpvv(@Value("${hotel.tpvv.url:}") String url, @Value("${hotel.tpvv.usuario:}") String usuario,
            @Value("${hotel.tpvv.password:}") String password, @Value("${hotel.tpvv.timeout:PT10S}") Duration timeout,
            @Value("${hotel.tpvv.simulado:false}") boolean simulado) {
        if (!url.isBlank() && !usuario.isBlank() && !password.isBlank()) {
            LOG.info("Pago con tarjeta: TPVV en {}", url);
            HttpClient cliente = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(timeout)
                    .build();
            JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(cliente);
            fabrica.setReadTimeout(timeout);
            return new TpvvPlp(RestClient.builder().baseUrl(url).requestFactory(fabrica).build(), usuario, password);
        }
        LOG.info("Pago con tarjeta: {}", simulado ? "TPVV simulado" : "no disponible (faltan las credenciales)");
        return simulado ? new TpvvSimulado() : new TpvvNoConfigurado();
    }
}
