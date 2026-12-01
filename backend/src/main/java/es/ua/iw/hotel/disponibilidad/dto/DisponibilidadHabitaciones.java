package es.ua.iw.hotel.disponibilidad.dto;

import java.time.LocalDate;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resultado de la búsqueda de habitaciones libres, ordenado por precio.")
public record DisponibilidadHabitaciones(
        @Schema(description = "Día de entrada (a partir de las 15:00).", example = "2027-06-28") LocalDate entrada,
        @Schema(description = "Día de salida (hasta las 12:00).", example = "2027-07-02") LocalDate salida,
        @Schema(example = "4") int noches,
        @Schema(example = "2") int huespedes,
        List<OpcionHabitacion> resultados) {
}
