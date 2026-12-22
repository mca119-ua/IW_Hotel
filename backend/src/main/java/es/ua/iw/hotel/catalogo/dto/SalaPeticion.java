package es.ua.iw.hotel.catalogo.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Schema(description = "Datos de una sala. Toda sala tiene tarifa por hora (RF-11), así que es obligatoria.")
public record SalaPeticion(
        @Schema(example = "Sala Levante") @NotBlank @Size(max = 80) String nombre,
        @Schema(example = "40") @NotNull @Positive Integer aforo,
        @Schema(example = "Sala para formaciones con luz natural.") @NotBlank @Size(max = 500) String descripcion,
        @Schema(example = "60") @Positive Integer superficieM2,
        @Schema(description = "Por defecto true.") Boolean activa,
        @Schema(example = "[\"Proyector\", \"Pizarra\"]") List<@NotBlank @Size(max = 60) String> equipamiento,
        @Schema(description = "Ids de suplementos de ámbito SALA que ofrece.", example = "[5, 6]")
        List<@NotNull Long> servicioIds,
        @NotNull @Valid TarifasDto tarifas) {
}
