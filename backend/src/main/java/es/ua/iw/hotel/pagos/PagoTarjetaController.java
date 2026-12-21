package es.ua.iw.hotel.pagos;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import es.ua.iw.hotel.reservas.ReservaService;
import es.ua.iw.hotel.reservas.dto.ReservaDto;
import es.ua.iw.hotel.seguridad.Roles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Pago con tarjeta", description = "Pago de una reserva mediante el TPVV de otro grupo (CU-05, RF-15, "
        + "RF-23). La API nunca recibe datos de tarjeta: se elige una tarjeta de prueba.")
public class PagoTarjetaController {

    private final PagoTarjetaService servicio;
    private final Tpvv tpvv;

    public PagoTarjetaController(PagoTarjetaService servicio, Tpvv tpvv) {
        this.servicio = servicio;
        this.tpvv = tpvv;
    }

    @Schema(description = "Si se puede pagar con tarjeta ahora.")
    public record EstadoPagoTarjeta(
            @Schema(description = "Si se puede reservar con metodoPago TARJETA_TPVV") boolean disponible,
            @Schema(description = "Si es el TPVV simulado de desarrollo") boolean simulado,
            @Schema(description = "Minutos que se retiene el espacio para pagar", example = "10")
            long minutosParaPagar) {
    }

    @Schema(description = "Pago con una tarjeta de prueba.")
    public record PagoTarjetaPeticion(@NotNull TarjetaPrueba tarjeta) {
    }

    @GetMapping("/pagos/tarjeta")
    @Operation(summary = "Saber si se puede pagar con tarjeta",
            description = "La web lo consulta para ofrecer o no el pago con tarjeta. Es público.")
    @ApiResponse(responseCode = "200", description = "Si está disponible y el plazo para pagar")
    public EstadoPagoTarjeta estadoPagoTarjeta() {
        return new EstadoPagoTarjeta(tpvv.disponible(), tpvv.simulado(), ReservaService.PLAZO_PAGO.toMinutes());
    }

    @PostMapping("/reservas/{localizador}/pago")
    @Operation(summary = "Pagar con tarjeta una reserva retenida",
            description = "Cobra una reserva en PENDIENTE_PAGO antes de `pago.caducaEn`. Aceptada: la reserva queda "
                    + "CONFIRMADA y se envía el correo. Rechazada: también responde 200, con el pago en RECHAZADO, y "
                    + "se puede repetir hasta que termine el plazo. Si el TPVV no responde (503), repetir la "
                    + "petición es seguro: no se cobra dos veces.")
    @ApiResponse(responseCode = "200", description = "La reserva con el resultado del pago")
    @ApiResponse(responseCode = "400", description = "Falta la tarjeta o no es válida")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "404", description = "No existe o no es tuya")
    @ApiResponse(responseCode = "409", description = "Ha terminado el plazo o no está pendiente de un pago con tarjeta")
    @ApiResponse(responseCode = "503", description = "El TPVV no responde o no está configurado")
    public ReservaDto pagarConTarjeta(@Parameter(example = "IMP-2612-7KQ4ZP") @PathVariable String localizador,
            @Valid @RequestBody PagoTarjetaPeticion peticion, @Parameter(hidden = true) Authentication auth) {
        return servicio.pagar(localizador, Long.valueOf(auth.getName()), Roles.esPersonal(auth), peticion.tarjeta());
    }
}
