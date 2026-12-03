package es.ua.iw.hotel.catalogo.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Habitación concreta del hotel. Su precio es el de su tipo (tipo.tarifas).")
public record HabitacionDto(
        @Schema(description = "Id del espacio; es el que se usa en las URL.", example = "15") Long id,
        @Schema(example = "210") int numero,
        @Schema(example = "2") int planta,
        @Schema(description = "Tipo de la habitación, con sus tarifas por temporada.") TipoHabitacionDto tipo,
        @Schema(example = "2") int plazas,
        @Schema(example = "Mar") String vistas,
        @Schema(example = "28") Integer superficieM2,
        @Schema(description = "Si es false, no aparece en la web ni se puede reservar (RF-28).") boolean activa,
        List<FotoDto> fotos) {
}
