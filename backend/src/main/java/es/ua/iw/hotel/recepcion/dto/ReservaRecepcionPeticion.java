package es.ua.iw.hotel.recepcion.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;

import es.ua.iw.hotel.reservas.dto.ReservaPeticion;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Petición de reserva presencial o telefónica desde recepción (CU-06, RF-05, RF-24, RF-26).")
public record ReservaRecepcionPeticion(
        @Schema(description = "Tipo de habitación que se reserva. Indica este o salaId, no los dos.", example = "2")
        Long tipoHabitacionId,
        @Schema(description = "Opcional (solo habitaciones): id de una habitación concreta preferida si está libre.")
        Long habitacionId,
        @Schema(description = "Sala que se reserva. Indica esta o tipoHabitacionId, no los dos.")
        Long salaId,
        @Schema(description = "Habitación: día de entrada (desde las 15:00)", example = "2027-06-28")
        LocalDate entrada,
        @Schema(description = "Habitación: día de salida (hasta las 12:00)", example = "2027-07-02")
        LocalDate salida,
        @Schema(description = "Sala: día de uso", example = "2027-03-10")
        LocalDate fecha,
        @Schema(description = "Sala: hora de inicio, en punto", example = "09:00", type = "string")
        LocalTime horaInicio,
        @Schema(description = "Sala: hora de fin, en punto", example = "13:00", type = "string")
        LocalTime horaFin,
        @Schema(description = "Sala: todo el día (se cobra como 8 horas, RF-17)")
        Boolean diaCompleto,
        @Schema(description = "Huéspedes (habitación) o asistentes (sala)", example = "2")
        @NotNull @Min(1) @Max(500) Integer personas,
        @Schema(description = "Ids de los suplementos elegidos", example = "[2]")
        @Size(max = 10) List<@NotNull Long> suplementos,
        @NotNull @Valid DatosClienteRecepcion cliente,
        @Schema(description = "Enviar correo de confirmación al cliente (RF-24). Por defecto true.", example = "true")
        Boolean enviarCorreo) {

    @JsonIgnore
    public boolean debeEnviarCorreo() {
        return !Boolean.FALSE.equals(enviarCorreo);
    }

    @JsonIgnore
    public ReservaPeticion aReservaPeticion() {
        return new ReservaPeticion(tipoHabitacionId, salaId, entrada, salida, fecha, horaInicio, horaFin, diaCompleto,
                personas, suplementos, null);
    }

    @JsonIgnore
    @Schema(hidden = true)
    @AssertTrue(message = "indica tipoHabitacionId (habitación) o salaId (sala), uno de los dos")
    public boolean isEspacio() {
        return (tipoHabitacionId == null) != (salaId == null);
    }

    @JsonIgnore
    @Schema(hidden = true)
    @AssertTrue(message = "para una habitación indica entrada y salida; para una sala, la fecha")
    public boolean isFechas() {
        if (tipoHabitacionId != null) {
            return entrada != null && salida != null;
        }
        return salaId == null || fecha != null;
    }
}
