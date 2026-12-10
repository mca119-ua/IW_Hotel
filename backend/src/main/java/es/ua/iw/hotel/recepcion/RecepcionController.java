package es.ua.iw.hotel.recepcion;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import es.ua.iw.hotel.comun.Respuestas;
import es.ua.iw.hotel.recepcion.dto.BloqueoDto;
import es.ua.iw.hotel.recepcion.dto.BloqueoPeticion;
import es.ua.iw.hotel.recepcion.dto.ReservaRecepcionDto;
import es.ua.iw.hotel.recepcion.dto.ReservaRecepcionPeticion;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/recepcion")
@Tag(name = "Recepción", description = "Operaciones de mostrador y teléfono: reservas presenciales, bloqueos de "
        + "espacios, panel del día, búsqueda de reservas, clientes y cobros. Requiere rol RECEPCION o WEBMASTER.")
public class RecepcionController {

    private final RecepcionService servicio;

    public RecepcionController(RecepcionService servicio) {
        this.servicio = servicio;
    }

    @PostMapping("/reservas")
    @Operation(summary = "Crear una reserva presencial o telefónica",
            description = "Crea una reserva con origen RECEPCION sobre un único espacio, reutilizando la comprobación "
                    + "de disponibilidad, aforo, fechas y cálculo de precio. Busca al cliente por correo o teléfono: "
                    + "si existe reutiliza su cuenta; si no, la crea en PENDIENTE_ACTIVACION y envía enlace de un solo "
                    + "uso (CU-06 a CU-08, RF-05, RF-24, RF-26).")
    @ApiResponse(responseCode = "201", description = "Reserva confirmada")
    @ApiResponse(responseCode = "400", description = "Datos no válidos (ver «errores»)")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "Requiere rol RECEPCION o WEBMASTER")
    @ApiResponse(responseCode = "404", description = "No existe el tipo de habitación, la sala o algún suplemento")
    @ApiResponse(responseCode = "409", description = "El espacio ya no está libre en esas fechas u horas")
    @ApiResponse(responseCode = "422", description = "Fechas pasadas, aforo superado, suplemento no permitido o cuenta desactivada")
    public ResponseEntity<ReservaRecepcionDto> crearReserva(@Valid @RequestBody ReservaRecepcionPeticion peticion,
            @Parameter(hidden = true) Authentication auth) {
        ReservaRecepcionDto creada = servicio.crearReserva(peticion, usuario(auth));
        return Respuestas.creado(creada.reserva().localizador(), creada);
    }

    @PostMapping("/bloqueos")
    @Operation(summary = "Bloquear un espacio",
            description = "Bloquea una habitación o sala en un periodo con motivo, registrando quién lo crea "
                    + "(CU-09, RF-07). Si hay reservas activas solapadas responde 409 listando «reservasAfectadas».")
    @ApiResponse(responseCode = "201", description = "Espacio bloqueado")
    @ApiResponse(responseCode = "400", description = "Datos no válidos")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "Requiere rol RECEPCION o WEBMASTER")
    @ApiResponse(responseCode = "404", description = "No existe el espacio")
    @ApiResponse(responseCode = "409", description = "Hay reservas activas solapadas (ver «reservasAfectadas») o ya existe un bloqueo")
    @ApiResponse(responseCode = "422", description = "Fechas no válidas o pasadas")
    public ResponseEntity<BloqueoDto> crearBloqueo(@Valid @RequestBody BloqueoPeticion peticion,
            @Parameter(hidden = true) Authentication auth) {
        BloqueoDto bloqueo = servicio.crearBloqueo(peticion, usuario(auth));
        return Respuestas.creado(bloqueo.id(), bloqueo);
    }

    @DeleteMapping("/bloqueos/{id}")
    @Operation(summary = "Desbloquear un espacio",
            description = "Libera un bloqueo activo y devuelve el espacio a la disponibilidad (CU-10, RF-07).")
    @ApiResponse(responseCode = "204", description = "Espacio desbloqueado")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "Requiere rol RECEPCION o WEBMASTER")
    @ApiResponse(responseCode = "404", description = "No existe el bloqueo o ya estaba liberado")
    public ResponseEntity<Void> desbloquear(@PathVariable Long id) {
        servicio.desbloquear(id);
        return ResponseEntity.noContent().build();
    }

    private static Long usuario(Authentication auth) {
        return Long.valueOf(auth.getName());
    }
}
