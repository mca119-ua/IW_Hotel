package es.ua.iw.hotel.reservas.dto;

import java.time.LocalDate;
import java.time.LocalTime;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = """
        Nuevas fechas de una reserva (CU-15). Habitación: entrada y salida. Sala: fecha y franja de horas \
        completas, o el día completo. El espacio, las personas y los suplementos no cambian.""")
public record ModificacionPeticion(
        @Schema(description = "Habitación: nuevo día de entrada", example = "2027-06-30") LocalDate entrada,
        @Schema(description = "Habitación: nuevo día de salida", example = "2027-07-03") LocalDate salida,
        @Schema(description = "Sala: nuevo día", example = "2027-07-11") LocalDate fecha,
        @Schema(description = "Sala: hora de inicio, en punto", example = "10:00", type = "string") LocalTime horaInicio,
        @Schema(description = "Sala: hora de fin, en punto", example = "14:00", type = "string") LocalTime horaFin,
        @Schema(description = "Sala: todo el día") Boolean diaCompleto) {
}
