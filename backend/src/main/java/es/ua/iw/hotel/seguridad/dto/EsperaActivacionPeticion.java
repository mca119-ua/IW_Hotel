package es.ua.iw.hotel.seguridad.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Identificador que devolvió el registro.")
public record EsperaActivacionPeticion(@NotBlank @Size(max = 200) String identificador) {
}
