package es.ua.iw.hotel.reservas;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import es.ua.iw.hotel.comun.Respuestas;
import es.ua.iw.hotel.reservas.dto.ReservaDto;
import es.ua.iw.hotel.reservas.dto.ReservaPeticion;
import es.ua.iw.hotel.seguridad.Roles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/reservas")
@Tag(name = "Reservas", description = "Reserva web de una habitación o una sala, con pago en el hotel o con tarjeta (CU-05). "
        + "Requiere sesión con la cuenta activada (RF-03, RF-40). Precios con IVA incluido.")
public class ReservaController {

    private final ReservaService servicio;

    public ReservaController(ReservaService servicio) {
        this.servicio = servicio;
    }

    @PostMapping
    @Operation(summary = "Reservar una habitación o una sala",
            description = "Vuelve a comprobar que el espacio está libre (sin bloqueos ni reservas que se solapen), "
                    + "calcula el precio con la tarifa de cada noche u hora y los suplementos, y deja la reserva "
                    + "CONFIRMADA con el pago EN_HOTEL pendiente. Con metodoPago TARJETA_TPVV queda PENDIENTE_PAGO y el "
                    + "espacio se retiene 10 minutos para pagarla con POST /reservas/{localizador}/pago. En una habitación, la API asigna la habitación "
                    + "libre del tipo pedido. Envía al cliente un correo con el localizador (RF-24).")
    @ApiResponse(responseCode = "201", description = "Reserva confirmada o retenida para pagar; la cabecera Location apunta a ella")
    @ApiResponse(responseCode = "400", description = "Faltan datos o tienen un formato incorrecto")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "404", description = "No existe el tipo de habitación, la sala o algún suplemento")
    @ApiResponse(responseCode = "409", description = "El espacio ya no está libre en esas fechas u horas")
    @ApiResponse(responseCode = "422", description = "Incumple una regla: cuenta sin activar, fechas pasadas o no "
            + "válidas, más huéspedes que plazas o más asistentes que aforo, suplemento no permitido o sin tarifa")
    @ApiResponse(responseCode = "503", description = "El pago con tarjeta no está disponible")
    public ResponseEntity<ReservaDto> crear(@Valid @RequestBody ReservaPeticion peticion,
            @Parameter(hidden = true) Authentication auth) {
        ReservaDto reserva = servicio.crear(peticion, usuario(auth));
        return Respuestas.creado(reserva.localizador(), reserva);
    }

    @GetMapping("/{localizador}")
    @Operation(summary = "Consultar una reserva",
            description = "Una reserva propia por su localizador (recepción y el webmaster ven cualquiera). "
                    + "Si es de otro cliente, responde 404.")
    @ApiResponse(responseCode = "200", description = "La reserva")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "404", description = "No existe o no es tuya")
    public ReservaDto consultar(@Parameter(example = "IMP-2612-7KQ4ZP") @PathVariable String localizador,
            @Parameter(hidden = true) Authentication auth) {
        return servicio.consultar(localizador, usuario(auth), Roles.esPersonal(auth));
    }

    @PostMapping("/{localizador}/cancelar")
    @Operation(summary = "Cancelar una reserva",
            description = "Cancela la reserva y libera el espacio. El cliente puede hacerlo hasta 48 horas antes de "
                    + "la entrada; después, debe llamar a recepción. Recepción y el webmaster pueden siempre (CU-15). "
                    + "Envía un correo al cliente.")
    @ApiResponse(responseCode = "200", description = "Reserva cancelada")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "404", description = "No existe o no es tuya")
    @ApiResponse(responseCode = "409", description = "Ya estaba cancelada")
    @ApiResponse(responseCode = "422", description = "Quedan menos de 48 horas para la entrada")
    public ReservaDto cancelar(@Parameter(example = "IMP-2612-7KQ4ZP") @PathVariable String localizador,
            @Parameter(hidden = true) Authentication auth) {
        return servicio.cancelar(localizador, usuario(auth), Roles.esPersonal(auth));
    }

    /** El sujeto del token es el id del usuario. */
    private static Long usuario(Authentication auth) {
        return Long.valueOf(auth.getName());
    }
}
