package es.ua.iw.hotel.catalogo.dto;

import es.ua.iw.hotel.modelo.Foto;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Foto de una habitación, sala o instalación.")
public record FotoDto(
        @Schema(example = "12") Long id,
        @Schema(example = "/img/sin-foto.svg") String url,
        @Schema(example = "0") int orden,
        @Schema(description = "Foto que se muestra en los listados.") boolean principal) {

    public static FotoDto de(Foto f) {
        return new FotoDto(f.getId(), f.getUrl(), f.getOrden(), f.isPrincipal());
    }
}
