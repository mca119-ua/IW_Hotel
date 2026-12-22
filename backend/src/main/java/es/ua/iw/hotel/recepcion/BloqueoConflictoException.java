package es.ua.iw.hotel.recepcion;

import java.time.OffsetDateTime;
import java.util.List;

import es.ua.iw.hotel.modelo.EstadoReserva;

/** Conflicto al intentar bloquear un espacio que ya tiene reservas activas en esas fechas (CU-09, RF-07). */
public class BloqueoConflictoException extends RuntimeException {

    private final List<ReservaAfectada> reservasAfectadas;

    public BloqueoConflictoException(String mensaje, List<ReservaAfectada> reservasAfectadas) {
        super(mensaje);
        this.reservasAfectadas = List.copyOf(reservasAfectadas);
    }

    public List<ReservaAfectada> getReservasAfectadas() {
        return reservasAfectadas;
    }

    public record ReservaAfectada(String localizador, EstadoReserva estado, OffsetDateTime inicio, OffsetDateTime fin,
            String cliente) {
    }
}
