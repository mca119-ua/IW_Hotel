package es.ua.iw.hotel.seguridad.dto;

import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Datos de la sesión abierta, para que la web sepa cuándo caduca y si se cierra por inactividad.")
public record SesionInfo(
        @Schema(description = "Si se marcó «Recordarme 30 días».") boolean recordar,
        @Schema(description = "Cuándo caduca la sesión (y el token).", example = "2026-12-03T18:30:00Z") Instant caducaEn,
        @Schema(description = "Segundos sin actividad tras los que se cierra la sesión; nulo con «Recordarme» "
                + "(RNF-06). La web debe avisar un minuto antes.", example = "1800") Long inactividadMaximaSegundos) {
}
