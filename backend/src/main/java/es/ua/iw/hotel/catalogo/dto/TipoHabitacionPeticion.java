package es.ua.iw.hotel.catalogo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TipoHabitacionPeticion(
        @Schema(example = "Triple vista jardín") @NotBlank @Size(max = 80) String nombre,
        @Schema(example = "Habitación para tres personas con vistas al jardín.") @Size(max = 500) String descripcion) {
}
