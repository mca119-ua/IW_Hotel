package es.ua.iw.hotel.recepcion.dto;

import java.time.OffsetDateTime;

import es.ua.iw.hotel.modelo.TipoEspacio;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Bloqueo temporal de una habitación o sala (CU-09, RF-07).")
public record BloqueoDto(
        Long id,
        Long espacioId,
        TipoEspacio tipoEspacio,
        String nombreEspacio,
        OffsetDateTime desde,
        OffsetDateTime hasta,
        String motivo,
        Long creadoPorId,
        String creadoPorNombre,
        OffsetDateTime creadoEn,
        OffsetDateTime liberadoEn) {
}
