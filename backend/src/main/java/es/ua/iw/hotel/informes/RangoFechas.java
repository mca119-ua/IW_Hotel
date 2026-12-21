package es.ua.iw.hotel.informes;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;

import es.ua.iw.hotel.comun.ReglaNegocioException;
import es.ua.iw.hotel.disponibilidad.PeriodoReserva;

/** Rango de fechas de un informe (RF-38), con los dos dias incluidos y en la zona del hotel. */
public record RangoFechas(LocalDate desde, LocalDate hasta) {

    public static final int MAX_DIAS = 366;
    private static final int PRIMER_ANIO = 2000;
    private static final int ULTIMO_ANIO = 2100;

    /** Sin fechas, el mes en curso completo; con una sola, hasta el limite del mes de esa fecha. */
    static RangoFechas de(LocalDate desde, LocalDate hasta, Clock reloj) {
        LocalDate referencia = desde != null ? desde
                : hasta != null ? hasta : LocalDate.now(reloj.withZone(PeriodoReserva.ZONA_HOTEL));
        if (fueraDeLimites(referencia) || (hasta != null && fueraDeLimites(hasta))) {
            throw new ReglaNegocioException("Las fechas deben estar entre los años " + PRIMER_ANIO + " y "
                    + ULTIMO_ANIO + ".");
        }
        YearMonth mes = YearMonth.from(referencia);
        LocalDate inicio = desde != null ? desde : mes.atDay(1);
        LocalDate fin = hasta != null ? hasta : mes.atEndOfMonth();
        if (inicio.isAfter(fin)) {
            throw new ReglaNegocioException("La fecha «desde» no puede ser posterior a la fecha «hasta».");
        }
        if (ChronoUnit.DAYS.between(inicio, fin) >= MAX_DIAS) {
            throw new ReglaNegocioException("El rango no puede superar " + MAX_DIAS + " días.");
        }
        return new RangoFechas(inicio, fin);
    }

    /** Las mismas fechas del año anterior; un fin de mes sigue siendo fin de mes (29 de febrero). */
    RangoFechas anioAnterior() {
        YearMonth mesFin = YearMonth.from(hasta);
        LocalDate fin = hasta.equals(mesFin.atEndOfMonth()) ? mesFin.minusYears(1).atEndOfMonth() : hasta.minusYears(1);
        return new RangoFechas(desde.minusYears(1), fin);
    }

    /** Primer instante del rango. */
    OffsetDateTime inicio() {
        return desde.atStartOfDay(PeriodoReserva.ZONA_HOTEL).toOffsetDateTime();
    }

    /** Primer instante fuera del rango (las 00:00 del dia siguiente a «hasta»). */
    OffsetDateTime fin() {
        return hasta.plusDays(1).atStartOfDay(PeriodoReserva.ZONA_HOTEL).toOffsetDateTime();
    }

    private static boolean fueraDeLimites(LocalDate fecha) {
        return fecha.getYear() < PRIMER_ANIO || fecha.getYear() > ULTIMO_ANIO;
    }
}
