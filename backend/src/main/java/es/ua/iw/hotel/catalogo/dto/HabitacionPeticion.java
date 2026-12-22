package es.ua.iw.hotel.catalogo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

@Schema(description = "Datos de una habitación. No lleva tarifas: se cobra al precio de su tipo.")
public record HabitacionPeticion(
        @Schema(example = "501") @NotNull @Positive Integer numero,
        @Schema(example = "5") @NotNull @PositiveOrZero @Max(50) Integer planta,
        @Schema(example = "2") @NotNull Long tipoId,
        @Schema(example = "2") @NotNull @Positive @Max(20) Integer plazas,
        @Schema(example = "Jardín") @Size(max = 40) String vistas,
        @Schema(example = "24") @Positive Integer superficieM2,
        @Schema(description = "Por defecto true.") Boolean activa) {
}
