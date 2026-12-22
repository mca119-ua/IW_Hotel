package es.ua.iw.hotel.disponibilidad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import es.ua.iw.hotel.comun.ReglaNegocioException;
import es.ua.iw.hotel.disponibilidad.dto.PrecioDia;
import es.ua.iw.hotel.modelo.NivelTemporada;
import es.ua.iw.hotel.modelo.Temporada;
import es.ua.iw.hotel.modelo.TemporadaPeriodo;

class CalculadoraPreciosTest {

    private static final Temporada MEDIA = new Temporada(NivelTemporada.MEDIA, "Temporada media");
    private static final Temporada ALTA = new Temporada(NivelTemporada.ALTA, "Temporada alta");

    private static final List<TemporadaPeriodo> TEMPORADAS = List.of(
            new TemporadaPeriodo(MEDIA, LocalDate.of(2027, 4, 1), LocalDate.of(2027, 6, 30)),
            new TemporadaPeriodo(ALTA, LocalDate.of(2027, 7, 1), LocalDate.of(2027, 8, 31)));

    private static final Map<NivelTemporada, BigDecimal> TARIFAS = Map.of(
            NivelTemporada.BAJA, new BigDecimal("75.00"),
            NivelTemporada.MEDIA, new BigDecimal("95.00"),
            NivelTemporada.ALTA, new BigDecimal("125.00"));

    @Test
    void cadaNocheSeCobraALaTarifaDeSuTemporada() {
        List<PrecioDia> noches = CalculadoraPrecios.noches(LocalDate.of(2027, 6, 29), LocalDate.of(2027, 7, 2),
                TEMPORADAS, TARIFAS);

        assertThat(noches).extracting(PrecioDia::temporada)
                .containsExactly(NivelTemporada.MEDIA, NivelTemporada.MEDIA, NivelTemporada.ALTA);
        assertThat(CalculadoraPrecios.total(noches)).isEqualByComparingTo("315.00");
        assertThat(CalculadoraPrecios.media(CalculadoraPrecios.total(noches), 3)).isEqualByComparingTo("105.00");
    }

    @Test
    void laNocheDeSalidaNoSeCobra() {
        List<PrecioDia> noches = CalculadoraPrecios.noches(LocalDate.of(2027, 6, 30), LocalDate.of(2027, 7, 1),
                TEMPORADAS, TARIFAS);

        assertThat(noches).hasSize(1);
        assertThat(noches.getFirst().precio()).isEqualByComparingTo("95.00");
    }

    @Test
    void sinTarifaParaUnNivelNoHayPrecio() {
        assertThat(CalculadoraPrecios.noches(LocalDate.of(2027, 7, 1), LocalDate.of(2027, 7, 2), TEMPORADAS,
                Map.of(NivelTemporada.MEDIA, BigDecimal.TEN))).isNull();
    }

    @Test
    void unaFechaSinTemporadaEsUnError() {
        assertThatThrownBy(() -> CalculadoraPrecios.nivelDe(LocalDate.of(2027, 1, 5), TEMPORADAS))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("2027-01-05");
    }

    @Test
    void salaPorHorasYPorDiaCompleto() {
        assertThat(CalculadoraPrecios.precioSala(new BigDecimal("40.00"), 4)).isEqualByComparingTo("160.00");
        assertThat(CalculadoraPrecios.precioSala(new BigDecimal("60.00"), CalculadoraPrecios.HORAS_DIA_COMPLETO))
                .isEqualByComparingTo("480.00");
    }
}
