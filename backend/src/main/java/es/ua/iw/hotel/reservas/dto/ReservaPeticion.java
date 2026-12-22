package es.ua.iw.hotel.reservas.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;

import es.ua.iw.hotel.modelo.MetodoPago;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = """
        Reserva de un único espacio (RF-14): un tipo de habitación (la habitación concreta se asigna al reservar) \
        o una sala. Para una habitación se indican entrada y salida; para una sala, la fecha y la franja de horas \
        completas o el día completo. Se paga en el hotel (por defecto) o con tarjeta.""")
public record ReservaPeticion(
        @Schema(description = "Tipo de habitación que se reserva. Indica este o salaId, no los dos.", example = "2")
        Long tipoHabitacionId,
        @Schema(description = "Sala que se reserva. Indica esta o tipoHabitacionId, no las dos.")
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
        @Schema(description = "Sala: todo el día (se cobra como 8 horas, RF-17); si es true se ignoran las horas")
        Boolean diaCompleto,
        @Schema(description = "Huéspedes (habitación) o asistentes (sala)", example = "2")
        @NotNull @Min(1) @Max(500) Integer personas,
        @Schema(description = "Ids de los suplementos elegidos: como mucho un régimen en una habitación; en una sala, "
                + "solo los servicios que ofrece (RF-41). La cantidad (noches, personas u horas) la calcula la API.",
                example = "[2]")
        @Size(max = 10) List<@NotNull Long> suplementos,
        @Schema(description = "Forma de pago. Con TARJETA_TPVV el espacio queda retenido 10 minutos para pagar",
                defaultValue = "EN_HOTEL")
        MetodoPago metodoPago) {

    @JsonIgnore
    public boolean esConTarjeta() {
        return metodoPago == MetodoPago.TARJETA_TPVV;
    }

    @JsonIgnore
    public boolean esHabitacion() {
        return tipoHabitacionId != null;
    }

    @JsonIgnore
    public boolean esDiaCompleto() {
        return Boolean.TRUE.equals(diaCompleto);
    }

    @JsonIgnore
    public List<Long> suplementosElegidos() {
        return suplementos == null ? List.of() : suplementos.stream().distinct().toList();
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
