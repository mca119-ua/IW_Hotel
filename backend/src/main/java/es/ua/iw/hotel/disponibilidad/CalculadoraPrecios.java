package es.ua.iw.hotel.disponibilidad;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import es.ua.iw.hotel.comun.ReglaNegocioException;
import es.ua.iw.hotel.disponibilidad.dto.PrecioDia;
import es.ua.iw.hotel.modelo.NivelTemporada;
import es.ua.iw.hotel.modelo.TemporadaPeriodo;

/** Calculo de precios por temporada. Sin estado ni acceso a datos, para poder probarlo aislado. */
public final class CalculadoraPrecios {

    /** Una sala reservada por dia completo cuesta 8 horas (RF-17). */
    public static final int HORAS_DIA_COMPLETO = 8;

    private CalculadoraPrecios() {
    }

    /** Temporada de una fecha. Si ningun periodo la cubre no se puede calcular el precio. */
    public static NivelTemporada nivelDe(LocalDate fecha, List<TemporadaPeriodo> periodos) {
        return periodos.stream()
                .filter(p -> p.contiene(fecha))
                .map(TemporadaPeriodo::getNivel)
                .findFirst()
                .orElseThrow(() -> new ReglaNegocioException(
                        "No hay temporada definida para el " + fecha + ": no se puede calcular el precio."));
    }

    /**
     * Precio de cada noche de una estancia [entrada, salida): cada noche se cobra a la tarifa (del tipo
     * de habitacion) de la temporada de su fecha, aunque la estancia cruce temporadas (RF-16).
     *
     * @return las noches, o null si al espacio le falta la tarifa de algun nivel necesario
     */
    public static List<PrecioDia> noches(LocalDate entrada, LocalDate salida, List<TemporadaPeriodo> periodos,
            Map<NivelTemporada, BigDecimal> tarifas) {
        List<PrecioDia> lineas = new ArrayList<>();
        for (LocalDate d = entrada; d.isBefore(salida); d = d.plusDays(1)) {
            NivelTemporada nivel = nivelDe(d, periodos);
            BigDecimal precio = tarifas.get(nivel);
            if (precio == null) {
                return null;
            }
            lineas.add(new PrecioDia(d, nivel, precio));
        }
        return lineas;
    }

    public static BigDecimal total(List<PrecioDia> lineas) {
        return lineas.stream().map(PrecioDia::precio).reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    /** Precio de una sala: horas x tarifa por hora; el dia completo cuenta como 8 horas (RF-17). */
    public static BigDecimal precioSala(BigDecimal tarifaHora, int horas) {
        return tarifaHora.multiply(BigDecimal.valueOf(horas)).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal media(BigDecimal total, int unidades) {
        return total.divide(BigDecimal.valueOf(unidades), 2, RoundingMode.HALF_UP);
    }
}
