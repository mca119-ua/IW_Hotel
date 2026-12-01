package es.ua.iw.hotel.catalogo.dto;

import es.ua.iw.hotel.modelo.TipoHabitacion;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Tipo de habitación. El cliente reserva un tipo y el número concreto se asigna al reservar. "
        + "El precio por noche depende del tipo y de la temporada.")
public record TipoHabitacionDto(
        @Schema(example = "3") Long id,
        @Schema(example = "Doble vista mar") String nombre,
        @Schema(example = "Habitación con cama king, balcón y vistas al mar.") String descripcion,
        @Schema(description = "Precio por noche en cada temporada.") TarifasDto tarifas) {

    public static TipoHabitacionDto de(TipoHabitacion t, TarifasDto tarifas) {
        return new TipoHabitacionDto(t.getId(), t.getNombre(), t.getDescripcion(), tarifas);
    }
}
