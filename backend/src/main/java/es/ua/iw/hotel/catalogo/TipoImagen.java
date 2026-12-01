package es.ua.iw.hotel.catalogo;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;

/**
 * Tipos de imagen que se pueden subir. El tipo se reconoce por los primeros bytes del fichero,
 * no por su nombre ni por la cabecera Content-Type que envia el cliente. SVG no se admite
 * porque puede llevar scripts.
 */
public enum TipoImagen {

    JPEG("image/jpeg"),
    PNG("image/png"),
    WEBP("image/webp");

    private static final byte[] FIRMA_PNG = { (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n' };

    private final String mime;

    TipoImagen(String mime) {
        this.mime = mime;
    }

    public String mime() {
        return mime;
    }

    public static Optional<TipoImagen> detectar(byte[] datos) {
        if (datos.length >= 3 && (datos[0] & 0xFF) == 0xFF && (datos[1] & 0xFF) == 0xD8 && (datos[2] & 0xFF) == 0xFF) {
            return Optional.of(JPEG);
        }
        if (datos.length >= 8 && Arrays.equals(Arrays.copyOf(datos, 8), FIRMA_PNG)) {
            return Optional.of(PNG);
        }
        if (datos.length >= 12 && ascii(datos, 0, 4).equals("RIFF") && ascii(datos, 8, 12).equals("WEBP")) {
            return Optional.of(WEBP);
        }
        return Optional.empty();
    }

    private static String ascii(byte[] datos, int desde, int hasta) {
        return new String(datos, desde, hasta - desde, StandardCharsets.US_ASCII);
    }
}
