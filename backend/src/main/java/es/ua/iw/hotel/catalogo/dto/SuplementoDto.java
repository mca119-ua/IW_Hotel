package es.ua.iw.hotel.catalogo.dto;

import java.math.BigDecimal;

import es.ua.iw.hotel.modelo.Suplemento;
import es.ua.iw.hotel.modelo.TipoEspacio;
import es.ua.iw.hotel.modelo.UnidadSuplemento;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Servicio adicional: régimen de habitación o servicio de sala (O-2).")
public record SuplementoDto(
        @Schema(example = "2") Long id,
        @Schema(description = "A qué tipo de espacio se aplica.") TipoEspacio ambito,
        @Schema(example = "Alojamiento y desayuno") String nombre,
        @Schema(description = "Precio por unidad, IVA incluido.", example = "24.00") BigDecimal precio,
        UnidadSuplemento unidad) {

    public static SuplementoDto de(Suplemento s) {
        return new SuplementoDto(s.getId(), s.getAmbito(), s.getNombre(), s.getPrecio(), s.getUnidad());
    }
}
