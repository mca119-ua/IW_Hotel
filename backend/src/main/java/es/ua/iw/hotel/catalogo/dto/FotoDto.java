package es.ua.iw.hotel.catalogo.dto;

import es.ua.iw.hotel.modelo.Foto;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Foto de una habitación, sala o instalación.")
public record FotoDto(
        @Schema(example = "12") Long id,
        @Schema(description = "Dirección de la imagen, relativa al servidor del hotel. En las fotos subidas es "
                + "/api/v1/fotos/{id}/imagen.", example = "/api/v1/fotos/12/imagen") String url,
        @Schema(description = "Tipo de la imagen; nulo en las imágenes estáticas de la web.", example = "image/jpeg")
        String tipo,
        @Schema(description = "Tamaño en bytes; nulo en las imágenes estáticas de la web.", example = "245113")
        Integer tamanoBytes,
        @Schema(example = "0") int orden,
        @Schema(description = "Foto que se muestra en los listados.") boolean principal) {

    public static final String RUTA_IMAGEN = "/api/v1/fotos/{id}/imagen";

    public static FotoDto de(Foto f) {
        String url = f.isSubida() ? RUTA_IMAGEN.replace("{id}", f.getId().toString()) : f.getUrl();
        return new FotoDto(f.getId(), url, f.getTipoMime(), f.getTamanoBytes(), f.getOrden(), f.isPrincipal());
    }
}
