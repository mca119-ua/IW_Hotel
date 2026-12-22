package es.ua.iw.hotel.catalogo;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class TipoImagenTest {

    static final byte[] PNG = { (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 13 };
    static final byte[] JPEG = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16 };
    static final byte[] WEBP = "RIFF\u0000\u0000\u0000\u0000WEBPVP8 ".getBytes(StandardCharsets.ISO_8859_1);

    @Test
    void reconoceLosTiposAdmitidosPorSuContenido() {
        assertThat(TipoImagen.detectar(PNG)).contains(TipoImagen.PNG);
        assertThat(TipoImagen.detectar(JPEG)).contains(TipoImagen.JPEG);
        assertThat(TipoImagen.detectar(WEBP)).contains(TipoImagen.WEBP);
    }

    @Test
    void rechazaLoQueNoEsUnaImagenAdmitida() {
        assertThat(TipoImagen.detectar("hola".getBytes(StandardCharsets.UTF_8))).isEmpty();
        assertThat(TipoImagen.detectar("<svg xmlns=\"http://www.w3.org/2000/svg\"/>".getBytes(StandardCharsets.UTF_8)))
                .isEmpty();
        assertThat(TipoImagen.detectar("GIF89a".getBytes(StandardCharsets.US_ASCII))).isEmpty();
        assertThat(TipoImagen.detectar(new byte[0])).isEmpty();
        assertThat(TipoImagen.detectar(new byte[] { (byte) 0x89, 'P' })).isEmpty();
    }
}
