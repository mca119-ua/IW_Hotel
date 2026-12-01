package es.ua.iw.hotel.catalogo.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Sala de conferencias reservable por horas o por día completo.")
public record SalaDto(
        @Schema(description = "Id del espacio; es el que se usa en las URL.", example = "41") Long id,
        @Schema(example = "Sala Poniente") String nombre,
        @Schema(description = "Número máximo de asistentes (RF-20).", example = "60") int aforo,
        @Schema(example = "Sala luminosa para reuniones y formación.") String descripcion,
        @Schema(example = "90") Integer superficieM2,
        @Schema(description = "Si es false, no aparece en la web ni se puede reservar.") boolean activa,
        @Schema(example = "[\"Climatización\", \"Pizarra\", \"Proyector\"]") List<String> equipamiento,
        @Schema(description = "Servicios adicionales que se pueden elegir al reservarla (RF-41).")
        List<SuplementoDto> servicios,
        @Schema(description = "Precio por hora en cada temporada. El día completo cuesta 8 horas.") TarifasDto tarifas,
        List<FotoDto> fotos) {
}
