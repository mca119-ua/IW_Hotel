package es.ua.iw.hotel.disponibilidad.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resultado de la búsqueda de salas libres, ordenado por precio.")
public record DisponibilidadSalas(
        @Schema(example = "2027-03-10") LocalDate fecha,
        @Schema(description = "Inicio de la franja; nulo en día completo.", example = "09:00") @JsonFormat(pattern = "HH:mm") LocalTime horaInicio,
        @Schema(description = "Fin de la franja; nulo en día completo.", example = "13:00") @JsonFormat(pattern = "HH:mm") LocalTime horaFin,
        boolean diaCompleto,
        @Schema(description = "Horas que se cobran (8 en día completo).", example = "4") int horasFacturadas,
        @Schema(example = "30") int asistentes,
        List<OpcionSala> resultados) {
}
