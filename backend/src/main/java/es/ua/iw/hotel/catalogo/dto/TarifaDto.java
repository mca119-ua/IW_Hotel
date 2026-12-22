package es.ua.iw.hotel.catalogo.dto;

import java.math.BigDecimal;

import es.ua.iw.hotel.modelo.NivelTemporada;
import es.ua.iw.hotel.modelo.Tarifa;
import es.ua.iw.hotel.modelo.UnidadSuplemento;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Precio de un tipo de habitación (por noche) o de una sala (por hora) en una temporada. "
        + "Lleva tipoHabitacionId o salaId, nunca ambos.")
public record TarifaDto(
        @Schema(example = "4") Long id,
        @Schema(example = "1") Long temporadaId,
        NivelTemporada temporada,
        @Schema(description = "Tipo de habitación; nulo si es de una sala.", example = "3") Long tipoHabitacionId,
        @Schema(description = "Sala; nulo si es de un tipo de habitación.", example = "null") Long salaId,
        @Schema(example = "95.00") BigDecimal precio,
        @Schema(description = "NOCHE en los tipos de habitación, HORA en las salas.") UnidadSuplemento unidad) {

    public static TarifaDto de(Tarifa t) {
        return new TarifaDto(t.getId(), t.getTemporada().getId(), t.getNivel(), t.getTipoHabitacionId(),
                t.getSalaId(), t.getPrecio(),
                t.getTipoHabitacionId() != null ? UnidadSuplemento.NOCHE : UnidadSuplemento.HORA);
    }
}
