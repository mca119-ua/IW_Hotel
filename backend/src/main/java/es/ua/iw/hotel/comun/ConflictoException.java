package es.ua.iw.hotel.comun;

/** La operacion choca con el estado actual de los datos (duplicado, en uso...). Responde 409. */
public class ConflictoException extends RuntimeException {

    public ConflictoException(String mensaje) {
        super(mensaje);
    }
}
