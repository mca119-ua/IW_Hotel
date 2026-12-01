package es.ua.iw.hotel.catalogo.dto;

import es.ua.iw.hotel.modelo.AccesoInstalacion;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record InstalacionPeticion(
        @Schema(example = "Piscina exterior") @NotBlank @Size(max = 80) String nombre,
        @Schema(example = "Piscina con solárium y servicio de toallas.") @Size(max = 1000) String descripcion,
        @Schema(example = "De junio a septiembre, 10:00 – 20:00") @Size(max = 120) String horario,
        @Schema(description = "Por defecto PUBLICO.") AccesoInstalacion acceso,
        @Schema(description = "Por defecto 0.", example = "6") @PositiveOrZero Integer orden,
        @Schema(description = "Por defecto true. Con false se oculta sin borrarla.") Boolean activa) {
}
