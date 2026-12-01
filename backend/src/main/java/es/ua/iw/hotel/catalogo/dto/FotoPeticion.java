package es.ua.iw.hotel.catalogo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.PositiveOrZero;

@Schema(description = "Datos de una foto que se pueden cambiar. Para cambiar la imagen, borrar la foto y subir otra.")
public record FotoPeticion(
        @Schema(description = "Posición en la galería; por defecto 0.", example = "1") @PositiveOrZero Integer orden,
        @Schema(description = "Si es la foto principal. Al marcarla, las demás del mismo elemento dejan de serlo.")
        Boolean principal) {
}
