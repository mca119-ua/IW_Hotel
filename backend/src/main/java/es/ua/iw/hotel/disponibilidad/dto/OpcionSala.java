package es.ua.iw.hotel.disponibilidad.dto;

import java.math.BigDecimal;

import es.ua.iw.hotel.catalogo.dto.SalaDto;
import es.ua.iw.hotel.modelo.NivelTemporada;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Una sala libre con su precio para la franja pedida.")
public record OpcionSala(
        SalaDto sala,
        NivelTemporada temporada,
        @Schema(example = "40.00") BigDecimal precioHora,
        @Schema(description = "Precio de la franja, IVA incluido y sin servicios adicionales.", example = "160.00")
        BigDecimal precioTotal) {
}
