package es.ua.iw.hotel.seguridad.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Token del enlace recibido por correo (el parámetro «token» de la URL).")
public record EnlacePeticion(@NotBlank String token) {
}
