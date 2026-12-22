package es.ua.iw.hotel.comun;

/** El recurso pedido no existe (o no es visible para quien lo pide). Responde 404. */
public class RecursoNoEncontradoException extends RuntimeException {

    public RecursoNoEncontradoException(String recurso, Object id) {
        super("No se ha encontrado: " + recurso + " " + id + ".");
    }
}
