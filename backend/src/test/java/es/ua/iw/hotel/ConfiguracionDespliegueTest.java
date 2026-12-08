package es.ua.iw.hotel;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;

/**
 * Ajustes de los que depende el despliegue en Render. Render da por bueno un despliegue solo si
 * /actuator/health responde 200: nada opcional (como el correo) puede ponerlo en DOWN.
 */
class ConfiguracionDespliegueTest {

    private static Properties cargar(String fichero) throws IOException {
        return PropertiesLoaderUtils.loadProperties(new ClassPathResource(fichero));
    }

    @Test
    void elCorreoNoCuentaParaLaSaludDeLaApi() throws IOException {
        assertThat(cargar("application.properties").getProperty("management.health.mail.enabled")).isEqualTo("false");
        assertThat(cargar("application-prod.properties").getProperty("management.health.mail.enabled")).isNull();
    }

    @Test
    void laApiEscuchaEnElPuertoQueDaElHosting() throws IOException {
        assertThat(cargar("application.properties").getProperty("server.port")).isEqualTo("${PORT:8080}");
    }
}
