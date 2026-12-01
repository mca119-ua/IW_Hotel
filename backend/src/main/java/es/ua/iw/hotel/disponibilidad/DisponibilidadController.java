package es.ua.iw.hotel.disponibilidad;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import es.ua.iw.hotel.disponibilidad.dto.DisponibilidadHabitaciones;
import es.ua.iw.hotel.disponibilidad.dto.DisponibilidadSalas;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;

@RestController
@RequestMapping("/api/v1/disponibilidad")
@Tag(name = "Disponibilidad", description = "Búsqueda de habitaciones y salas libres con su precio (CU-04, RF-04). "
        + "Un espacio está libre si está activo y no tiene bloqueos, reservas confirmadas ni retenciones de pago en "
        + "vigor que se solapen con lo pedido. Precios con IVA incluido y sin suplementos.")
public class DisponibilidadController {

    private final DisponibilidadService servicio;

    public DisponibilidadController(DisponibilidadService servicio) {
        this.servicio = servicio;
    }

    @GetMapping("/habitaciones")
    @Operation(summary = "Buscar habitaciones libres",
            description = "Devuelve los tipos de habitación con alguna habitación libre entre la entrada (15:00) y la "
                    + "salida (12:00), con el precio de cada noche según su temporada (RF-16). Ordenados por precio.")
    @ApiResponse(responseCode = "200", description = "Resultados (la lista puede estar vacía)")
    @ApiResponse(responseCode = "400", description = "Falta un parámetro obligatorio o tiene un formato incorrecto")
    @ApiResponse(responseCode = "422", description = "Fechas pasadas, salida no posterior a la entrada, más de 60 "
            + "noches o fechas sin temporada definida")
    public DisponibilidadHabitaciones habitaciones(
            @Parameter(description = "Día de entrada (AAAA-MM-DD)", example = "2027-06-28")
            @RequestParam LocalDate entrada,
            @Parameter(description = "Día de salida (AAAA-MM-DD)", example = "2027-07-02")
            @RequestParam LocalDate salida,
            @Parameter(description = "Número de huéspedes; por defecto 1") @RequestParam(defaultValue = "1")
            @Min(1) @Max(20) int huespedes,
            @Parameter(description = "Solo este tipo de habitación") @RequestParam(required = false) Long tipoId,
            @Parameter(description = "Vistas (sin distinguir mayúsculas)", example = "Mar")
            @RequestParam(required = false) String vistas,
            @RequestParam(required = false) Integer planta,
            @Parameter(description = "Precio medio por noche máximo, IVA incluido", example = "150")
            @RequestParam(required = false) @Positive BigDecimal precioMax) {
        return servicio.habitaciones(new DisponibilidadService.ConsultaHabitaciones(entrada, salida, huespedes, tipoId,
                vistas, planta, precioMax));
    }

    @GetMapping("/salas")
    @Operation(summary = "Buscar salas libres",
            description = "Para una fecha, por franja de horas completas (horaInicio y horaFin) o por día completo "
                    + "(diaCompleto=true, que cuesta 8 horas, RF-17). Solo salas con aforo suficiente (RF-20) y con todo "
                    + "el equipamiento pedido. Ordenadas por precio.")
    @ApiResponse(responseCode = "200", description = "Resultados (la lista puede estar vacía)")
    @ApiResponse(responseCode = "400", description = "Falta un parámetro obligatorio o tiene un formato incorrecto")
    @ApiResponse(responseCode = "422", description = "Fecha u hora pasadas, franja no válida o fecha sin temporada")
    public DisponibilidadSalas salas(
            @Parameter(description = "Día (AAAA-MM-DD)", example = "2027-03-10") @RequestParam LocalDate fecha,
            @Parameter(description = "Hora de inicio (HH:mm), en punto", example = "09:00")
            @RequestParam(required = false) LocalTime horaInicio,
            @Parameter(description = "Hora de fin (HH:mm), en punto", example = "13:00")
            @RequestParam(required = false) LocalTime horaFin,
            @Parameter(description = "Reservar el día completo; si es true se ignoran las horas")
            @RequestParam(defaultValue = "false") boolean diaCompleto,
            @Parameter(description = "Número de asistentes; por defecto 1") @RequestParam(defaultValue = "1")
            @Min(1) int asistentes,
            @Parameter(description = "Equipamiento exigido; se puede repetir", example = "Proyector")
            @RequestParam(required = false) List<String> equipamiento) {
        return servicio.salas(new DisponibilidadService.ConsultaSalas(fecha, horaInicio, horaFin, diaCompleto,
                asistentes, equipamiento));
    }
}
