package es.ua.iw.hotel.cliente.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

@Schema(description = "Motivo opcional de la cancelación (CU-15).")
public record CancelacionPeticion(
        @Schema(example = "Cambio de planes") @Size(max = 300) String motivo) {
}
