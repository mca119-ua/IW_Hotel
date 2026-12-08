package es.ua.iw.hotel.disponibilidad;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

import es.ua.iw.hotel.comun.ReglaNegocioException;

/**
 * Periodo de una estancia o del uso de una sala, ya validado con las reglas de fechas (RF-19).
 * Lo usan la busqueda de disponibilidad y la reserva, para que apliquen exactamente las mismas reglas.
 *
 * @param inicio entrada (15:00) o inicio de la franja de la sala, en la zona del hotel
 * @param fin    salida (12:00) o fin de la franja
 * @param noches noches de la estancia (0 en una sala)
 * @param horas  horas que se cobran de la sala; el dia completo cuenta 8 (0 en una habitacion)
 */
public record PeriodoReserva(OffsetDateTime inicio, OffsetDateTime fin, int noches, int horas) {

    public static final ZoneId ZONA_HOTEL = ZoneId.of("Europe/Madrid");
    /** Entrada a partir de las 15:00 y salida hasta las 12:00 (docs/Diagramas.md). */
    public static final LocalTime HORA_ENTRADA = LocalTime.of(15, 0);
    public static final LocalTime HORA_SALIDA = LocalTime.of(12, 0);
    public static final int MAX_NOCHES = 60;

    /** Estancia en una habitacion: de la entrada a las 15:00 a la salida a las 12:00. */
    public static PeriodoReserva estancia(LocalDate entrada, LocalDate salida, Clock reloj) {
        LocalDate hoy = LocalDate.now(reloj.withZone(ZONA_HOTEL));
        if (entrada.isBefore(hoy)) {
            throw new ReglaNegocioException("La fecha de entrada no puede ser pasada.");
        }
        if (!salida.isAfter(entrada)) {
            throw new ReglaNegocioException("La fecha de salida debe ser posterior a la de entrada.");
        }
        int noches = (int) ChronoUnit.DAYS.between(entrada, salida);
        if (noches > MAX_NOCHES) {
            throw new ReglaNegocioException("La estancia no puede superar " + MAX_NOCHES + " noches.");
        }
        return new PeriodoReserva(enHotel(entrada.atTime(HORA_ENTRADA)), enHotel(salida.atTime(HORA_SALIDA)), noches, 0);
    }

    /** Uso de una sala: por horas completas en un dia, o el dia completo (que se cobra como 8 horas, RF-17). */
    public static PeriodoReserva sala(LocalDate fecha, LocalTime horaInicio, LocalTime horaFin, boolean diaCompleto,
            Clock reloj) {
        LocalDateTime ahora = LocalDateTime.now(reloj.withZone(ZONA_HOTEL));
        LocalDate hoy = ahora.toLocalDate();
        if (fecha.isBefore(hoy)) {
            throw new ReglaNegocioException("La fecha no puede ser pasada.");
        }
        if (diaCompleto) {
            if (fecha.equals(hoy)) {
                throw new ReglaNegocioException("Para hoy solo se puede reservar por horas.");
            }
            return new PeriodoReserva(enHotel(fecha.atStartOfDay()), enHotel(fecha.plusDays(1).atStartOfDay()), 0,
                    CalculadoraPrecios.HORAS_DIA_COMPLETO);
        }
        if (horaInicio == null || horaFin == null) {
            throw new ReglaNegocioException("Indica horaInicio y horaFin, o diaCompleto=true.");
        }
        if (horaInicio.getMinute() != 0 || horaFin.getMinute() != 0) {
            throw new ReglaNegocioException("Las salas se reservan por horas completas (p. ej. 09:00 a 13:00).");
        }
        if (!horaFin.isAfter(horaInicio)) {
            throw new ReglaNegocioException("La hora de fin debe ser posterior a la de inicio.");
        }
        LocalDateTime inicio = fecha.atTime(horaInicio);
        if (inicio.isBefore(ahora)) {
            throw new ReglaNegocioException("La hora de inicio ya ha pasado.");
        }
        LocalDateTime fin = fecha.atTime(horaFin);
        return new PeriodoReserva(enHotel(inicio), enHotel(fin), 0, (int) ChronoUnit.HOURS.between(inicio, fin));
    }

    private static OffsetDateTime enHotel(LocalDateTime local) {
        return local.atZone(ZONA_HOTEL).toOffsetDateTime();
    }
}
