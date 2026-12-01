package es.ua.iw.hotel.seguridad;

/**
 * Correo o contrasena incorrectos, o cuenta no activa. El mensaje es siempre el mismo
 * para no revelar que correos tienen cuenta (RNF-07). Responde 401.
 */
public class CredencialesInvalidasException extends RuntimeException {

    public CredencialesInvalidasException() {
        super("Correo o contraseña incorrectos.");
    }
}
