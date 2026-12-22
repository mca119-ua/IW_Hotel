package es.ua.iw.hotel.disponibilidad.dto;

import java.math.BigDecimal;
import java.util.List;

import es.ua.iw.hotel.catalogo.dto.TipoHabitacionDto;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Un tipo de habitación con habitaciones libres. El precio es el de la habitación más "
        + "barata de ese tipo que cumple los filtros; el número concreto se asigna al reservar.")
public record OpcionHabitacion(
        TipoHabitacionDto tipo,
        @Schema(example = "2") int plazas,
        @Schema(example = "Mar") String vistas,
        @Schema(example = "28") Integer superficieM2,
        @Schema(description = "Cuántas habitaciones de este tipo están libres y cumplen los filtros.", example = "9")
        int habitacionesDisponibles,
        @Schema(description = "Precio de la estancia, IVA incluido y sin suplementos.", example = "240.00")
        BigDecimal precioTotal,
        @Schema(example = "120.00") BigDecimal precioMedioNoche,
        @Schema(description = "Precio de cada noche.") List<PrecioDia> desglose,
        @Schema(description = "URL de la foto principal, si tiene.", example = "/img/sin-foto.svg") String foto) {
}
