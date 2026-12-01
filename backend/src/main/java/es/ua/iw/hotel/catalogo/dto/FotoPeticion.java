package es.ua.iw.hotel.catalogo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

@Schema(description = "Datos de una foto. La imagen no se sube: se indica su URL (absoluta o relativa a la web).")
public record FotoPeticion(
        @Schema(example = "/img/habitaciones/101.jpg") @NotBlank @Size(max = 300) String url,
        @Schema(description = "Posición en la galería; por defecto 0.", example = "1") @PositiveOrZero Integer orden,
        @Schema(description = "Si es la foto principal. Al marcarla, las demás del mismo elemento dejan de serlo.")
        Boolean principal) {
}
