package es.ua.iw.hotel.usuarios.dto;

import es.ua.iw.hotel.modelo.EstadoUsuario;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Estado que se quiere dar a la cuenta.")
public record EstadoUsuarioPeticion(
        @Schema(description = "ACTIVO o DESACTIVADO", example = "DESACTIVADO") @NotNull EstadoUsuario estado) {
}
