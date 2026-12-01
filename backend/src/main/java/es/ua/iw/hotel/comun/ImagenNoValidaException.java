package es.ua.iw.hotel.comun;

/** El fichero subido no es una imagen admitida (JPEG, PNG o WebP). Responde 415. */
public class ImagenNoValidaException extends RuntimeException {

    public ImagenNoValidaException(String mensaje) {
        super(mensaje);
    }
}
