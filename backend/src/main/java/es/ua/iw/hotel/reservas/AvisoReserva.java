package es.ua.iw.hotel.reservas;

import es.ua.iw.hotel.correo.ServicioCorreo.DatosReserva;

/**
 * Evento que se publica al crear, modificar o cancelar una reserva, con lo necesario para el correo al cliente.
 * El correo se envia cuando la transaccion se ha confirmado ({@link CorreoReservas}): si la reserva
 * no llega a guardarse, no sale ningun correo.
 */
public record AvisoReserva(Tipo tipo, String email, String nombre, DatosReserva datos) {

    public enum Tipo {
        CONFIRMADA, MODIFICADA, CANCELADA
    }
}
