package es.ua.iw.hotel.informes;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

/** Escritura de las celdas del CSV y rangos de fechas (#62), sin base de datos. */
class ExportadorInformesTest {

    @Test
    void celdasDelCsv() {
        assertThat(ExportadorInformes.celdaCsv(new BigDecimal("-1234.50"))).isEqualTo("-1234,50");
        assertThat(ExportadorInformes.celdaCsv(12L)).isEqualTo("12");
        assertThat(ExportadorInformes.celdaCsv("Sala; \"Mar\"")).isEqualTo("\"Sala; \"\"Mar\"\"\"");
        // El nombre de una sala no puede ejecutarse como formula
        assertThat(ExportadorInformes.celdaCsv("=1+1")).isEqualTo("'=1+1");
    }

    @Test
    void elAnioAnteriorConservaElFinDeMes() {
        assertThat(new RangoFechas(LocalDate.of(2025, 2, 1), LocalDate.of(2025, 2, 28)).anioAnterior())
                .isEqualTo(new RangoFechas(LocalDate.of(2024, 2, 1), LocalDate.of(2024, 2, 29)));
        assertThat(new RangoFechas(LocalDate.of(2026, 11, 3), LocalDate.of(2026, 11, 9)).anioAnterior())
                .isEqualTo(new RangoFechas(LocalDate.of(2025, 11, 3), LocalDate.of(2025, 11, 9)));
    }
}
