package es.ua.iw.hotel.recepcion.dto;

import java.time.OffsetDateTime;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Datos para bloquear un espacio desde recepción (CU-09, RF-07).")
public record BloqueoPeticion(
        @Schema(description = "Id del espacio (habitación o sala) a bloquear", example = "1")
        @NotNull Long espacioId,
        @Schema(description = "Inicio del bloqueo (ISO 8601)", example = "2027-07-10T15:00:00+02:00")
        @NotNull OffsetDateTime desde,
        @Schema(description = "Fin del bloqueo (ISO 8601), posterior a «desde»", example = "2027-07-12T12:00:00+02:00")
        @NotNull OffsetDateTime hasta,
        @Schema(description = "Motivo del bloqueo (mantenimiento, reforma, evento interno…)", example = "Pintura y mantenimiento")
        @NotBlank @Size(max = 200) String motivo) {
}
