package es.ua.iw.hotel.catalogo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Datos de un tipo de habitación. Sus tarifas son obligatorias: todas las habitaciones del tipo "
        + "se cobran a ese precio (RF-11).")
public record TipoHabitacionPeticion(
        @Schema(example = "Triple vista jardín") @NotBlank @Size(max = 80) String nombre,
        @Schema(example = "Habitación para tres personas con vistas al jardín.") @Size(max = 500) String descripcion,
        @Schema(description = "Precio por noche en cada temporada.") @NotNull @Valid TarifasDto tarifas) {
}
