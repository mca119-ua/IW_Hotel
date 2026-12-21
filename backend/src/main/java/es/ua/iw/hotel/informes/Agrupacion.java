package es.ua.iw.hotel.informes;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/** Detalle de la evolucion de un informe: por dia ({@code 2026-11-14}) o por mes ({@code 2026-11}). */
public enum Agrupacion {
    DIA, MES;

    String clave(LocalDate dia) {
        return this == DIA ? dia.toString() : YearMonth.from(dia).toString();
    }

    /** Todos los periodos del rango, en orden: tambien los que no tienen datos, para poder dibujar la grafica. */
    List<String> claves(RangoFechas rango) {
        return rango.desde().datesUntil(rango.hasta().plusDays(1)).map(this::clave).distinct().toList();
    }
}
