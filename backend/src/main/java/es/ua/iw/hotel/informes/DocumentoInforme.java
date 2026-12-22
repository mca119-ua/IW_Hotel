package es.ua.iw.hotel.informes;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Stream;

import es.ua.iw.hotel.informes.dto.InformeIngresos;
import es.ua.iw.hotel.informes.dto.InformeOcupacion;
import es.ua.iw.hotel.informes.dto.InformeOcupacion.LineaOcupacion;
import es.ua.iw.hotel.informes.dto.InformeReservas;
import es.ua.iw.hotel.informes.dto.InformeReservas.DesgloseReservas;
import es.ua.iw.hotel.informes.dto.InformeResumen;
import es.ua.iw.hotel.informes.dto.InformeSalas;
import es.ua.iw.hotel.informes.dto.InformeSalas.LineaSala;

/**
 * Un informe en forma de tablas, para exportarlo igual en CSV y en PDF. Las celdas son texto o numeros
 * (cada formato los escribe a su manera).
 */
record DocumentoInforme(String titulo, String explicacion, List<Tabla> tablas) {

    record Tabla(String titulo, List<String> cabecera, List<List<Object>> filas) {
    }

    static DocumentoInforme de(InformeResumen r) {
        return new DocumentoInforme("Resumen",
                "Los ingresos son netos (cobrado menos devuelto) y la ocupación descuenta las habitaciones bloqueadas.",
                List.of(new Tabla("Indicadores", List.of("Indicador", "Valor"), List.of(
                        List.of("Ingresos (€)", r.ingresos()),
                        List.of("Ocupación de habitaciones (%)", r.ocupacion()),
                        List.of("Noches ocupadas", r.nochesOcupadas()),
                        List.of("Noches disponibles", r.nochesDisponibles()),
                        List.of("Reservas", r.reservas()),
                        List.of("Reservas canceladas", r.reservasCanceladas()),
                        List.of("Uso de salas (%)", r.usoSalas()),
                        List.of("Horas de sala reservadas", r.horasSalas())))));
    }

    static DocumentoInforme de(InformeReservas r) {
        return new DocumentoInforme("Informe de reservas", r.explicacion(), List.of(
                new Tabla("Total", List.of("Concepto", "Reservas"), List.of(List.of("Reservas hechas", r.total()))),
                desglose("Por estado", r.porEstado()),
                desglose("Por origen", r.porOrigen()),
                desglose("Por tipo de espacio", r.porTipoEspacio()),
                tabla("Evolución", List.of("Periodo", "Total", "Web", "Recepción", "Habitaciones", "Salas",
                        "Canceladas"), r.porPeriodo(), p -> List.of(p.periodo(), p.total(), p.web(), p.recepcion(),
                                p.habitaciones(), p.salas(), p.canceladas()))));
    }

    static DocumentoInforme de(InformeOcupacion o) {
        return new DocumentoInforme("Informe de ocupación", o.explicacion(), Stream.of(
                ocupacion("Total", List.of(o.total())),
                o.diaMaximo() == null ? null : ocupacion("Día de más ocupación", List.of(o.diaMaximo())),
                ocupacion("Por tipo de habitación", o.porTipo()),
                ocupacion("Por planta", o.porPlanta()),
                ocupacion("Evolución", o.porPeriodo())).filter(Objects::nonNull).toList());
    }

    static DocumentoInforme de(InformeIngresos i) {
        return new DocumentoInforme("Informe de ingresos", i.explicacion(), List.of(
                new Tabla("Total", List.of("Cobrado (€)", "Devuelto (€)", "Neto (€)", "Neto año anterior (€)",
                        "Variación (%)"), List.of(List.of(i.cobrado(), i.devuelto(), i.neto(), i.netoAnioAnterior(),
                                i.variacion() == null ? "" : i.variacion()))),
                tabla("Por método de pago", List.of("Método", "Cobrado (€)", "Devuelto (€)", "Neto (€)"),
                        i.porMetodo(), m -> List.of(etiqueta(m.metodo().name()), m.cobrado(), m.devuelto(), m.neto())),
                tabla("Por mes", List.of("Mes", "Cobrado (€)", "Devuelto (€)", "Neto (€)", "En el hotel (€)",
                        "Con tarjeta (€)", "Año anterior (€)"), i.porMes(), m -> List.of(m.mes(), m.cobrado(),
                                m.devuelto(), m.neto(), m.netoEnHotel(), m.netoTarjeta(), m.netoAnioAnterior()))));
    }

    static DocumentoInforme de(InformeSalas s) {
        return new DocumentoInforme("Informe de uso de salas", s.explicacion(), List.of(
                salas("Total", List.of(s.total())),
                salas("Por sala", s.porSala()),
                salas("Evolución", s.porPeriodo())));
    }

    private static Tabla desglose(String titulo, List<DesgloseReservas> lineas) {
        return tabla(titulo, List.of("Concepto", "Reservas", "% del total"), lineas,
                d -> List.of(etiqueta(d.nombre()), d.total(), d.porcentaje()));
    }

    private static Tabla ocupacion(String titulo, List<LineaOcupacion> lineas) {
        return tabla(titulo, List.of("Concepto", "Noches totales", "Bloqueadas", "Disponibles", "Ocupadas",
                "Ocupación (%)"), lineas, l -> List.of(l.nombre(), l.nochesTotales(), l.nochesBloqueadas(),
                        l.nochesDisponibles(), l.nochesOcupadas(), l.ocupacion()));
    }

    private static Tabla salas(String titulo, List<LineaSala> lineas) {
        return tabla(titulo, List.of("Concepto", "Reservas", "Horas reservadas", "Horas disponibles", "Uso (%)",
                "Ingresos (€)"), lineas, l -> List.of(l.nombre(), l.reservas(), l.horasReservadas(),
                        l.horasDisponibles(), l.ocupacion(), l.ingresos()));
    }

    private static <T> Tabla tabla(String titulo, List<String> cabecera, List<T> lineas,
            Function<T, List<Object>> fila) {
        return new Tabla(titulo, cabecera, lineas.stream().map(fila).toList());
    }

    /** Texto que se muestra para cada valor de los enumerados. */
    private static String etiqueta(String valor) {
        return switch (valor) {
            case "PENDIENTE_PAGO" -> "Pendiente de pago";
            case "CONFIRMADA" -> "Confirmada";
            case "CANCELADA" -> "Cancelada";
            case "WEB" -> "Web";
            case "RECEPCION" -> "Recepción";
            case "HABITACION" -> "Habitación";
            case "SALA" -> "Sala";
            case "EN_HOTEL" -> "En el hotel";
            case "TARJETA_TPVV" -> "Con tarjeta";
            default -> valor;
        };
    }
}
