package es.ua.iw.hotel.pagos;

/** El TPVV no responde, no esta configurado o contesta algo inesperado. Responde 503. */
public class TpvvException extends RuntimeException {

    public TpvvException(String mensaje) {
        super(mensaje);
    }

    public TpvvException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
