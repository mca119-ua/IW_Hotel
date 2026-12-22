package es.ua.iw.hotel.catalogo.dto;

import java.math.BigDecimal;

import es.ua.iw.hotel.modelo.TipoEspacio;
import es.ua.iw.hotel.modelo.UnidadSuplemento;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record SuplementoPeticion(
        @NotNull TipoEspacio ambito,
        @Schema(example = "Media pensión") @NotBlank @Size(max = 80) String nombre,
        @Schema(example = "60.00") @NotNull @PositiveOrZero @Digits(integer = 8, fraction = 2) BigDecimal precio,
        @NotNull UnidadSuplemento unidad) {
}
