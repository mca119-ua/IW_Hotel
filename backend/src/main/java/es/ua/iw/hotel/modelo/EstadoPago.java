package es.ua.iw.hotel.modelo;

/** Estado de un pago. CANCELADO si el pago con tarjeta no se completa a tiempo (RF-15). */
public enum EstadoPago {
    PENDIENTE, PAGADO, RECHAZADO, CANCELADO, REEMBOLSADO
}
