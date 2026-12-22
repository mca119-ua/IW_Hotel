package es.ua.iw.hotel.recepcion;

import java.time.LocalDate;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import es.ua.iw.hotel.cliente.dto.CancelacionPeticion;
import es.ua.iw.hotel.comun.Respuestas;
import es.ua.iw.hotel.modelo.EstadoReserva;
import es.ua.iw.hotel.modelo.TipoEspacio;
import es.ua.iw.hotel.recepcion.dto.BloqueoDto;
import es.ua.iw.hotel.recepcion.dto.BloqueoPeticion;
import es.ua.iw.hotel.recepcion.dto.ClienteAlojadoDto;
import es.ua.iw.hotel.recepcion.dto.ClienteRecepcionDto;
import es.ua.iw.hotel.recepcion.dto.CobroDto;
import es.ua.iw.hotel.recepcion.dto.CobroPeticion;
import es.ua.iw.hotel.recepcion.dto.PanelDiaDto;
import es.ua.iw.hotel.recepcion.dto.ReservaRecepcionDetalleDto;
import es.ua.iw.hotel.recepcion.dto.ReservaRecepcionDto;
import es.ua.iw.hotel.recepcion.dto.ReservaRecepcionPeticion;
import es.ua.iw.hotel.reservas.ReservaService;
import es.ua.iw.hotel.reservas.dto.ModificacionPeticion;
import es.ua.iw.hotel.reservas.dto.ModificacionReserva;
import es.ua.iw.hotel.reservas.dto.ReservaDto;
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
    private final RecepcionPanelService panelService;
    private final ReservaService reservaService;

    public RecepcionController(RecepcionService servicio, RecepcionPanelService panelService,
            ReservaService reservaService) {
        this.servicio = servicio;
        this.panelService = panelService;
        this.reservaService = reservaService;
    }

    @GetMapping("/panel")
    @Operation(summary = "Panel del día en recepción",
            description = "Llegadas, salidas, ocupación y espacios bloqueados del día indicado o de hoy (CU-21, RF-13).")
    @ApiResponse(responseCode = "200", description = "Resumen operativo del día")
    public PanelDiaDto panel(@RequestParam(required = false) LocalDate fecha) {
        return panelService.panel(fecha);
    }

    @GetMapping("/reservas")
    @Operation(summary = "Buscar reservas desde recepción",
            description = "Filtros combinables por localizador, cliente (nombre/correo), teléfono, estado, fecha de "
                    + "entrada y tipo de espacio. Incluye cliente, origen, quién la creó y estado de cobro (CU-21, RF-26, RF-36).")
    @ApiResponse(responseCode = "200", description = "Reservas que coinciden con los filtros")
    public List<ReservaRecepcionDetalleDto> buscarReservas(
            @RequestParam(required = false) String localizador,
            @RequestParam(required = false) String cliente,
            @RequestParam(required = false) String telefono,
            @RequestParam(required = false) EstadoReserva estado,
            @RequestParam(required = false) LocalDate entrada,
            @RequestParam(required = false) TipoEspacio tipo) {
        return panelService.buscarReservas(localizador, cliente, telefono, estado, entrada, tipo);
    }

    @PatchMapping("/reservas/{localizador}")
    @Operation(summary = "Modificar una reserva desde recepción (sin límite de 48 h)",
            description = "Cambia las fechas de cualquier reserva confirmada sin restricción de 48 h (CU-15, HU-19). "
                    + "Recompra disponibilidad y devuelve la diferencia de precio. Con simular=true solo calcula sin guardar.")
    @ApiResponse(responseCode = "200", description = "Reserva modificada o simulación del cambio")
    @ApiResponse(responseCode = "404", description = "No existe la reserva")
    @ApiResponse(responseCode = "409", description = "No está confirmada o el espacio no está libre en las nuevas fechas")
    @ApiResponse(responseCode = "422", description = "Fechas no válidas")
    public ModificacionReserva modificarReserva(@PathVariable String localizador,
            @RequestParam(defaultValue = "false") boolean simular,
            @Valid @RequestBody ModificacionPeticion peticion,
            @Parameter(hidden = true) Authentication auth) {
        return reservaService.modificar(localizador, usuario(auth), true, peticion, simular);
    }

    @PostMapping("/reservas/{localizador}/cancelar")
    @Operation(summary = "Cancelar una reserva desde recepción (sin límite de 48 h)",
            description = "Cancela cualquier reserva en cualquier momento, libera el espacio, anula o reembolsa el pago "
                    + "y envía correo al cliente (CU-15, RF-25).")
    @ApiResponse(responseCode = "200", description = "Reserva cancelada")
    @ApiResponse(responseCode = "404", description = "No existe la reserva")
    @ApiResponse(responseCode = "409", description = "Ya estaba cancelada")
    public ReservaDto cancelarReserva(@PathVariable String localizador,
            @Valid @RequestBody(required = false) CancelacionPeticion peticion,
            @Parameter(hidden = true) Authentication auth) {
        return reservaService.cancelar(localizador, usuario(auth), true,
                peticion == null ? null : peticion.motivo());
    }

    @GetMapping("/clientes")
    @Operation(summary = "Directorio de clientes",
            description = "Lista los clientes registrados, con filtro opcional por nombre, correo o teléfono.")
    @ApiResponse(responseCode = "200", description = "Clientes")
    public List<ClienteRecepcionDto> listarClientes(@RequestParam(required = false) String buscar) {
        return panelService.listarClientes(buscar);
    }

    @GetMapping("/clientes/alojados")
    @Operation(summary = "Clientes alojados hoy",
            description = "Clientes con alguna reserva no cancelada en curso hoy y su importe pendiente (CU-22, RF-37).")
    @ApiResponse(responseCode = "200", description = "Clientes alojados con sus reservas activas")
    public List<ClienteAlojadoDto> clientesAlojados(@RequestParam(required = false) LocalDate fecha) {
        return panelService.clientesAlojados(fecha);
    }

    @GetMapping("/pagos/pendientes")
    @Operation(summary = "Reservas con pagos pendientes",
            description = "Reservas activas con importe pendiente de cobro en el hotel (CU-22, RF-37).")
    @ApiResponse(responseCode = "200", description = "Reservas con cobro pendiente")
    public List<ReservaRecepcionDetalleDto> pagosPendientes() {
        return panelService.pagosPendientes();
    }

    @PostMapping("/reservas/{localizador}/pagos")
    @Operation(summary = "Registrar cobro en el hotel",
            description = "Registra un cobro (método EN_HOTEL, estado PAGADO) sobre una reserva activa. Si no se envía "
                    + "importe, cobra todo lo pendiente (CU-22, RF-37).")
    @ApiResponse(responseCode = "201", description = "Cobro registrado")
    @ApiResponse(responseCode = "404", description = "No existe la reserva")
    @ApiResponse(responseCode = "409", description = "La reserva está cancelada o ya está completamente pagada")
    @ApiResponse(responseCode = "422", description = "El importe es inválido o supera el pendiente")
    public ResponseEntity<CobroDto> registrarCobro(@PathVariable String localizador,
            @Valid @RequestBody(required = false) CobroPeticion peticion) {
        CobroDto cobro = panelService.registrarCobro(localizador, peticion);
        return Respuestas.creado(cobro.pagoId(), cobro);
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
