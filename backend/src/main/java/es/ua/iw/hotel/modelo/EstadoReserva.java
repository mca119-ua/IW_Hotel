package es.ua.iw.hotel.modelo;

/** Estado de una reserva. PENDIENTE_PAGO solo mientras dura la retencion del pago con tarjeta (RF-15). */
public enum EstadoReserva {
    PENDIENTE_PAGO, CONFIRMADA, CANCELADA
}
