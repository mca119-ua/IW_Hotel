package es.ua.iw.hotel.informes;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.ua.iw.hotel.informes.InformesRepository.FilaIngresos;
import es.ua.iw.hotel.informes.InformesRepository.FilaOcupacion;
import es.ua.iw.hotel.informes.InformesRepository.FilaReservas;
import es.ua.iw.hotel.informes.InformesRepository.FilaSala;
import es.ua.iw.hotel.informes.dto.InformeIngresos;
import es.ua.iw.hotel.informes.dto.InformeIngresos.IngresosMes;
import es.ua.iw.hotel.informes.dto.InformeIngresos.IngresosMetodo;
import es.ua.iw.hotel.informes.dto.InformeOcupacion;
import es.ua.iw.hotel.informes.dto.InformeOcupacion.LineaOcupacion;
import es.ua.iw.hotel.informes.dto.InformeReservas;
import es.ua.iw.hotel.informes.dto.InformeReservas.DesgloseReservas;
import es.ua.iw.hotel.informes.dto.InformeReservas.ReservasPeriodo;
import es.ua.iw.hotel.informes.dto.InformeResumen;
import es.ua.iw.hotel.informes.dto.InformeSalas;
import es.ua.iw.hotel.informes.dto.InformeSalas.LineaSala;
import es.ua.iw.hotel.modelo.EstadoReserva;
import es.ua.iw.hotel.modelo.MetodoPago;
import es.ua.iw.hotel.modelo.OrigenReserva;
import es.ua.iw.hotel.modelo.TipoEspacio;

/** Informes agregados del webmaster (CU-12 a CU-14, RF-09, RF-38): solo totales, sin datos personales. */
@Service
@Transactional(readOnly = true)
public class InformesService {

    static final String EXPLICACION_RESERVAS = "Reservas hechas (creadas) entre las dos fechas, con el estado que "
            + "tienen ahora. El total incluye las canceladas.";
    static final String EXPLICACION_OCUPACION = "Ocupación = noches ocupadas / noches disponibles. Las disponibles "
            + "son las habitaciones activas por cada noche del rango, descontando las bloqueadas. Solo ocupan las "
            + "reservas confirmadas, y la noche del día de salida no cuenta.";
    static final String EXPLICACION_INGRESOS = "Dinero cobrado en su fecha de pago menos las devoluciones en la fecha "
            + "de la cancelación o del cambio de fechas. No cuentan los pagos pendientes, rechazados ni cancelados.";
    static final String EXPLICACION_SALAS = "Reservas confirmadas que se usan en el rango. Cada sala ofrece 8 horas al "
            + "día, descontando las bloqueadas; el día completo cuenta como 8 horas y las que pasan de 8 en un día no "
            + "suben el porcentaje. Los ingresos son lo pagado de esas reservas, sin lo devuelto, sea cual sea la fecha de pago.";

    private static final String TOTAL = "Total";

    private final InformesRepository repositorio;
    private final Clock reloj;

    public InformesService(InformesRepository repositorio, Clock reloj) {
        this.repositorio = repositorio;
        this.reloj = reloj;
    }

    /** Valida el rango; sin fechas, el mes en curso. */
    public RangoFechas rango(LocalDate desde, LocalDate hasta) {
        return RangoFechas.de(desde, hasta, reloj);
    }

    /** Tarjetas del panel del webmaster (RF-13). */
    public InformeResumen resumen(RangoFechas rango) {
        LineaOcupacion ocupacion = lineaOcupacion(TOTAL, repositorio.ocupacion(rango));
        LineaSala salas = lineaSala(TOTAL, repositorio.salas(rango));
        List<FilaReservas> reservas = repositorio.reservas(rango);
        return new InformeResumen(rango.desde(), rango.hasta(), neto(repositorio.ingresos(rango)),
                ocupacion.ocupacion(), ocupacion.nochesOcupadas(), ocupacion.nochesDisponibles(),
                contar(reservas, f -> true), contar(reservas, f -> f.estado() == EstadoReserva.CANCELADA),
                salas.ocupacion(), salas.horasReservadas());
    }

    public InformeReservas reservas(RangoFechas rango, Agrupacion agrupacion) {
        List<FilaReservas> filas = repositorio.reservas(rango);
        Map<String, List<FilaReservas>> porPeriodo = agrupar(filas, f -> agrupacion.clave(f.dia()));
        return new InformeReservas(rango.desde(), rango.hasta(), EXPLICACION_RESERVAS, contar(filas, f -> true),
                desglose(filas, EstadoReserva.values(), FilaReservas::estado),
                desglose(filas, OrigenReserva.values(), FilaReservas::origen),
                desglose(filas, TipoEspacio.values(), FilaReservas::tipo),
                agrupacion.claves(rango).stream()
                        .map(p -> reservasPeriodo(p, porPeriodo.getOrDefault(p, List.of()))).toList());
    }

    public InformeOcupacion ocupacion(RangoFechas rango, Agrupacion agrupacion) {
        List<FilaOcupacion> filas = repositorio.ocupacion(rango);
        LineaOcupacion diaMaximo = lineasOcupacion(filas, f -> f.noche().toString()).stream()
                .filter(l -> l.nochesOcupadas() > 0)
                .max(Comparator.comparing(LineaOcupacion::ocupacion)
                        .thenComparing(LineaOcupacion::nombre, Comparator.reverseOrder())) // a igualdad, el primero
                .orElse(null);
        return new InformeOcupacion(rango.desde(), rango.hasta(), EXPLICACION_OCUPACION, lineaOcupacion(TOTAL, filas),
                diaMaximo,
                lineasOcupacion(filas, f -> agrupacion.clave(f.noche())),
                lineasOcupacion(filas, FilaOcupacion::tipo),
                // La planta se agrupa como numero para que la 10 no vaya antes que la 2
                agrupar(filas, FilaOcupacion::planta).entrySet().stream()
                        .map(e -> lineaOcupacion("Planta " + e.getKey(), e.getValue())).toList());
    }

    public InformeIngresos ingresos(RangoFechas rango) {
        List<FilaIngresos> filas = repositorio.ingresos(rango);
        List<FilaIngresos> anteriores = repositorio.ingresos(rango.anioAnterior());
        Map<String, List<FilaIngresos>> porMes = agrupar(filas, FilaIngresos::mes);
        Map<String, List<FilaIngresos>> porMesAnterior = agrupar(anteriores, FilaIngresos::mes);
        BigDecimal neto = neto(filas);
        BigDecimal netoAnterior = neto(anteriores);
        return new InformeIngresos(rango.desde(), rango.hasta(), EXPLICACION_INGRESOS,
                cobrado(filas), devuelto(filas), neto, netoAnterior,
                netoAnterior.signum() > 0 ? porcentaje(neto.subtract(netoAnterior), netoAnterior) : null,
                Agrupacion.MES.claves(rango).stream()
                        .map(mes -> ingresosMes(mes, porMes.getOrDefault(mes, List.of()), porMesAnterior
                                .getOrDefault(YearMonth.parse(mes).minusYears(1).toString(), List.of())))
                        .toList(),
                Arrays.stream(MetodoPago.values()).map(m -> {
                    List<FilaIngresos> suyas = deMetodo(filas, m);
                    return new IngresosMetodo(m, cobrado(suyas), devuelto(suyas), neto(suyas));
                }).toList());
    }

    public InformeSalas salas(RangoFechas rango, Agrupacion agrupacion) {
        List<FilaSala> filas = repositorio.salas(rango);
        return new InformeSalas(rango.desde(), rango.hasta(), EXPLICACION_SALAS, lineaSala(TOTAL, filas),
                lineasSala(filas, FilaSala::sala), lineasSala(filas, f -> agrupacion.clave(f.dia())));
    }

    // ───────────── Reservas ─────────────

    private static long contar(List<FilaReservas> filas, Predicate<FilaReservas> filtro) {
        return filas.stream().filter(filtro).mapToLong(FilaReservas::total).sum();
    }

    private static <T extends Enum<T>> List<DesgloseReservas> desglose(List<FilaReservas> filas, T[] valores,
            Function<FilaReservas, T> campo) {
        long total = contar(filas, f -> true);
        return Arrays.stream(valores).map(v -> {
            long suyas = contar(filas, f -> campo.apply(f) == v);
            return new DesgloseReservas(v.name(), suyas, porcentaje(suyas, total));
        }).toList();
    }

    private static ReservasPeriodo reservasPeriodo(String periodo, List<FilaReservas> filas) {
        return new ReservasPeriodo(periodo, contar(filas, f -> true),
                contar(filas, f -> f.origen() == OrigenReserva.WEB),
                contar(filas, f -> f.origen() == OrigenReserva.RECEPCION),
                contar(filas, f -> f.tipo() == TipoEspacio.HABITACION),
                contar(filas, f -> f.tipo() == TipoEspacio.SALA),
                contar(filas, f -> f.estado() == EstadoReserva.CANCELADA));
    }

    // ───────────── Ocupacion ─────────────

    private static List<LineaOcupacion> lineasOcupacion(List<FilaOcupacion> filas,
            Function<FilaOcupacion, String> clave) {
        return agrupar(filas, clave).entrySet().stream().map(e -> lineaOcupacion(e.getKey(), e.getValue())).toList();
    }

    private static LineaOcupacion lineaOcupacion(String nombre, List<FilaOcupacion> filas) {
        long total = filas.stream().mapToLong(FilaOcupacion::total).sum();
        long bloqueadas = filas.stream().mapToLong(FilaOcupacion::bloqueadas).sum();
        long ocupadas = filas.stream().mapToLong(FilaOcupacion::ocupadas).sum();
        long disponibles = total - bloqueadas;
        return new LineaOcupacion(nombre, total, bloqueadas, disponibles, ocupadas, porcentaje(ocupadas, disponibles));
    }

    // ───────────── Ingresos ─────────────

    private static IngresosMes ingresosMes(String mes, List<FilaIngresos> filas, List<FilaIngresos> anteriores) {
        return new IngresosMes(mes, cobrado(filas), devuelto(filas), neto(filas),
                neto(deMetodo(filas, MetodoPago.EN_HOTEL)), neto(deMetodo(filas, MetodoPago.TARJETA_TPVV)),
                neto(anteriores));
    }

    private static List<FilaIngresos> deMetodo(List<FilaIngresos> filas, MetodoPago metodo) {
        return filas.stream().filter(f -> f.metodo() == metodo).toList();
    }

    private static BigDecimal cobrado(List<FilaIngresos> filas) {
        return sumar(filas, FilaIngresos::cobrado, 2);
    }

    private static BigDecimal devuelto(List<FilaIngresos> filas) {
        return sumar(filas, FilaIngresos::devuelto, 2);
    }

    private static BigDecimal neto(List<FilaIngresos> filas) {
        return cobrado(filas).subtract(devuelto(filas));
    }

    // ───────────── Salas ─────────────

    private static List<LineaSala> lineasSala(List<FilaSala> filas, Function<FilaSala, String> clave) {
        return agrupar(filas, clave).entrySet().stream().map(e -> lineaSala(e.getKey(), e.getValue())).toList();
    }

    private static LineaSala lineaSala(String nombre, List<FilaSala> filas) {
        return new LineaSala(nombre, filas.stream().mapToLong(FilaSala::reservas).sum(),
                sumar(filas, FilaSala::horas, 1), sumar(filas, FilaSala::disponibles, 1),
                porcentaje(sumar(filas, FilaSala::horasJornada, 4), sumar(filas, FilaSala::disponibles, 4)),
                sumar(filas, FilaSala::ingresos, 2));
    }

    // ───────────── Comun ─────────────

    /** Grupos ordenados por su clave (las fechas en ISO 8601 quedan en orden cronologico). */
    private static <T, K extends Comparable<K>> Map<K, List<T>> agrupar(List<T> filas, Function<T, K> clave) {
        return filas.stream().collect(Collectors.groupingBy(clave, TreeMap::new, Collectors.toList()));
    }

    private static <T> BigDecimal sumar(List<T> filas, Function<T, BigDecimal> campo, int decimales) {
        return filas.stream().map(campo).reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(decimales, RoundingMode.HALF_UP);
    }

    private static BigDecimal porcentaje(long parte, long total) {
        return porcentaje(BigDecimal.valueOf(parte), BigDecimal.valueOf(total));
    }

    /** Con un decimal; 0 si no hay nada sobre lo que calcularlo. */
    private static BigDecimal porcentaje(BigDecimal parte, BigDecimal total) {
        return total.signum() == 0 ? BigDecimal.ZERO.setScale(1)
                : parte.multiply(BigDecimal.valueOf(100)).divide(total, 1, RoundingMode.HALF_UP);
    }
}
