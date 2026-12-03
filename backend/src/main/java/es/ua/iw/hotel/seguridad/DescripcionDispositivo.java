package es.ua.iw.hotel.seguridad;

import java.util.Locale;

/**
 * Describe el dispositivo de una sesion a partir de la cabecera User-Agent, p. ej. «Chrome · Windows»,
 * para que el cliente reconozca sus sesiones abiertas (RF-31). Es orientativo: no hace falta precision.
 */
public final class DescripcionDispositivo {

    static final int LONGITUD_MAXIMA = 160;

    private DescripcionDispositivo() {
    }

    public static String de(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return "Dispositivo desconocido";
        }
        String ua = userAgent.toLowerCase(Locale.ROOT);
        String descripcion = navegador(ua) + " · " + sistema(ua);
        return descripcion.length() > LONGITUD_MAXIMA ? descripcion.substring(0, LONGITUD_MAXIMA) : descripcion;
    }

    private static String navegador(String ua) {
        // El orden importa: Edge y Opera tambien dicen «chrome», y Chrome tambien dice «safari»
        if (ua.contains("edg/") || ua.contains("edga/") || ua.contains("edgios/")) {
            return "Edge";
        }
        if (ua.contains("opr/") || ua.contains("opera")) {
            return "Opera";
        }
        if (ua.contains("firefox/") || ua.contains("fxios/")) {
            return "Firefox";
        }
        if (ua.contains("chrome/") || ua.contains("crios/")) {
            return "Chrome";
        }
        if (ua.contains("safari/")) {
            return "Safari";
        }
        if (ua.contains("postman") || ua.contains("curl") || ua.contains("python") || ua.contains("java")) {
            return "Programa";
        }
        return "Navegador";
    }

    private static String sistema(String ua) {
        if (ua.contains("iphone") || ua.contains("ipad") || ua.contains("ipod")) {
            return ua.contains("ipad") ? "iPad" : "iPhone";
        }
        if (ua.contains("android")) {
            return "Android";
        }
        if (ua.contains("windows")) {
            return "Windows";
        }
        if (ua.contains("mac os x") || ua.contains("macintosh")) {
            return "macOS";
        }
        if (ua.contains("linux")) {
            return "Linux";
        }
        return "otro sistema";
    }
}
