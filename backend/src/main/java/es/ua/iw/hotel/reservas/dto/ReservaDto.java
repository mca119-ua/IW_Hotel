package es.ua.iw.hotel.reservas.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

import es.ua.iw.hotel.modelo.EstadoPago;
import es.ua.iw.hotel.modelo.EstadoReserva;
import es.ua.iw.hotel.modelo.MetodoPago;
import es.ua.iw.hotel.modelo.OrigenReserva;
import es.ua.iw.hotel.modelo.TipoEspacio;
import es.ua.iw.hotel.modelo.UnidadSuplemento;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Reserva con su desglose de precio (IVA incluido) y el plazo para cancelarla por la web (RF-22).")
public record ReservaDto(
        @Schema(description = "Localizador único (RF-24)", example = "IMP-2612-7KQ4ZP") String localizador,
        EstadoReserva estado,
        OrigenReserva origen,
        EspacioReservado espacio,
        @Schema(description = "Entrada (15:00) o inicio del uso de la sala, hora del hotel",
                example = "2027-06-28T15:00:00+02:00") OffsetDateTime inicio,
        @Schema(description = "Salida (12:00) o fin del uso de la sala, hora del hotel",
                example = "2027-07-02T12:00:00+02:00") OffsetDateTime fin,
        @Schema(description = "Noches de la estancia (solo habitaciones)", example = "4") Integer noches,
        @Schema(description = "Horas que se cobran (solo salas; el día completo cuenta 8)") Integer horas,
        @Schema(description = "Sala reservada para todo el día (solo salas)") Boolean diaCompleto,
        @Schema(description = "Huéspedes o asistentes", example = "2") int personas,
        @Schema(description = "Precio del espacio en todo el periodo, IVA incluido", example = "480.00")
        BigDecimal precioEspacio,
        List<LineaSuplemento> suplementos,
        @Schema(description = "Espacio más suplementos, IVA incluido", example = "576.00") BigDecimal total,
        PagoReserva pago,
        @Schema(description = "Hasta cuándo puede el cliente cancelarla por la web: 48 h antes de la entrada")
        OffsetDateTime cancelableHasta,
        @Schema(description = "Si quien la consulta puede cancelarla ahora") boolean sePuedeCancelar,
        OffsetDateTime creadaEn,
        @Schema(description = "Último cambio (modificación o cancelación); nulo si no ha cambiado")
        OffsetDateTime modificadaEn,
        OffsetDateTime canceladaEn,
        @Schema(description = "Motivo indicado al cancelar, si lo hay") String motivoCancelacion) {

    @Schema(description = "Espacio reservado: la habitación asignada o la sala.")
    public record EspacioReservado(
            TipoEspacio tipo,
            @Schema(example = "214") Long id,
            @Schema(example = "Habitación 214") String nombre,
            @Schema(description = "Solo habitaciones", example = "2") Long tipoHabitacionId,
            @Schema(description = "Solo habitaciones", example = "Doble superior") String tipoHabitacion) {
    }

    @Schema(description = "Suplemento elegido, con el precio congelado al reservar (RF-27).")
    public record LineaSuplemento(
            @Schema(example = "2") Long id,
            @Schema(example = "Alojamiento y desayuno") String nombre,
            UnidadSuplemento unidad,
            @Schema(description = "Noches, personas u horas", example = "4") int cantidad,
            @Schema(example = "24.00") BigDecimal precioUnitario,
            @Schema(example = "96.00") BigDecimal importe) {
    }

    @Schema(description = "Pago de la reserva: el pendiente si lo hay y, si no, el último; y las sumas de todos sus pagos.")
    public record PagoReserva(MetodoPago metodo, EstadoPago estado,
            @Schema(description = "Importe de este pago", example = "576.00") BigDecimal importe,
            @Schema(description = "Cobrado en total, sin lo devuelto", example = "0.00") BigDecimal pagado,
            @Schema(description = "Lo que falta por cobrar", example = "576.00") BigDecimal pendiente,
            @Schema(description = "Devuelto en total, por cambios de fechas o por la cancelación", example = "0.00")
            BigDecimal devuelto,
            @Schema(description = "Lo que se está devolviendo a la tarjeta y aún no ha completado el TPVV", example = "0.00")
            BigDecimal enDevolucion,
            @Schema(description = "Hasta cuándo se puede pagar con tarjeta; solo en reservas PENDIENTE_PAGO")
            OffsetDateTime caducaEn) {
    }
}
