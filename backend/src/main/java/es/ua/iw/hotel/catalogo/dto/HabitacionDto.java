package es.ua.iw.hotel.catalogo.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Habitación concreta del hotel.")
public record HabitacionDto(
        @Schema(description = "Id del espacio; es el que se usa en las URL.", example = "15") Long id,
        @Schema(example = "210") int numero,
        @Schema(example = "2") int planta,
        TipoHabitacionDto tipo,
        @Schema(example = "2") int plazas,
        @Schema(example = "Mar") String vistas,
        @Schema(example = "28") Integer superficieM2,
        @Schema(description = "Si es false, no aparece en la web ni se puede reservar (RF-28).") boolean activa,
        @Schema(description = "Precio por noche en cada temporada.") TarifasDto tarifas,
        List<FotoDto> fotos) {
}
