package es.ua.iw.hotel.comun;

/** La peticion es correcta en forma pero incumple una regla del negocio. Responde 422. */
public class ReglaNegocioException extends RuntimeException {

    public ReglaNegocioException(String mensaje) {
        super(mensaje);
    }
}
