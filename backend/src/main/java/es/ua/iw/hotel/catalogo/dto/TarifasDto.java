package es.ua.iw.hotel.catalogo.dto;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

@Schema(description = "Precio del espacio en cada nivel de temporada, IVA incluido: por noche en las "
        + "habitaciones y por hora en las salas (una sala por día completo cuesta 8 horas, RF-17).")
public record TarifasDto(
        @Schema(example = "75.00") @NotNull @PositiveOrZero @Digits(integer = 8, fraction = 2) BigDecimal baja,
        @Schema(example = "95.00") @NotNull @PositiveOrZero @Digits(integer = 8, fraction = 2) BigDecimal media,
        @Schema(example = "125.00") @NotNull @PositiveOrZero @Digits(integer = 8, fraction = 2) BigDecimal alta) {
}
