package es.ua.iw.hotel.seguridad.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Token de acceso. Se envía en la cabecera «Authorization: Bearer <accessToken>».")
public record TokenRespuesta(
        @Schema(description = "JWT firmado (HS256).") String accessToken,
        @Schema(example = "Bearer") String tokenType,
        @Schema(description = "Segundos de validez del token.", example = "3600") long expiresIn,
        UsuarioActual usuario) {
}
