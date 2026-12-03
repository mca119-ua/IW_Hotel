package es.ua.iw.hotel.seguridad;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DescripcionDispositivoTest {

    @Test
    void reconoceLosNavegadoresYSistemasHabituales() {
        assertThat(DescripcionDispositivo.de(
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36"))
                .isEqualTo("Chrome · Windows");
        assertThat(DescripcionDispositivo.de(
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/131.0 Safari/537.36 Edg/131.0"))
                .isEqualTo("Edge · Windows");
        assertThat(DescripcionDispositivo.de(
                "Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 Version/18.0 Mobile/15E148 Safari/604.1"))
                .isEqualTo("Safari · iPhone");
        assertThat(DescripcionDispositivo.de("Mozilla/5.0 (X11; Linux x86_64; rv:133.0) Gecko/20100101 Firefox/133.0"))
                .isEqualTo("Firefox · Linux");
        assertThat(DescripcionDispositivo.de(
                "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 Chrome/131.0 Mobile Safari/537.36"))
                .isEqualTo("Chrome · Android");
    }

    @Test
    void sinCabeceraDevuelveUnTextoGenerico() {
        assertThat(DescripcionDispositivo.de(null)).isEqualTo("Dispositivo desconocido");
        assertThat(DescripcionDispositivo.de("  ")).isEqualTo("Dispositivo desconocido");
        assertThat(DescripcionDispositivo.de("curl/8.5.0")).isEqualTo("Programa · otro sistema");
    }
}
