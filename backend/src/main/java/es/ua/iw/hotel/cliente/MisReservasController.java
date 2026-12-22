package es.ua.iw.hotel.cliente;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import es.ua.iw.hotel.cliente.dto.CancelacionPeticion;
import es.ua.iw.hotel.cliente.dto.MisReservas;
import es.ua.iw.hotel.comun.ConflictoException;
import es.ua.iw.hotel.modelo.EstadoReserva;
import es.ua.iw.hotel.reservas.ReservaService;
import es.ua.iw.hotel.reservas.dto.ModificacionPeticion;
import es.ua.iw.hotel.reservas.dto.ModificacionReserva;
import es.ua.iw.hotel.reservas.dto.ReservaDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/mis-reservas")
@Tag(name = "Área de cliente: mis reservas", description = "Reservas del usuario de la sesión: consultarlas, buscarlas, "
        + "cambiar sus fechas o cancelarlas hasta 48 h antes de la entrada, y descargar el justificante y el evento "
        + "de calendario (CU-15, CU-16, RF-35).")
public class MisReservasController {

    private final ReservaService reservas;
    private final PerfilService perfil;
    private final DocumentosReserva documentos;
    private final Clock reloj;

    public MisReservasController(ReservaService reservas, PerfilService perfil, DocumentosReserva documentos,
            Clock reloj) {
        this.reservas = reservas;
        this.perfil = perfil;
        this.documentos = documentos;
        this.reloj = reloj;
    }

    @GetMapping
    @Operation(summary = "Mis reservas",
            description = "Las reservas del usuario separadas en futuras (incluida la estancia en curso), pasadas y "
                    + "canceladas. Con «localizador» se filtran las que lo contienen, sin distinguir mayúsculas.")
    @ApiResponse(responseCode = "200", description = "Reservas del usuario (las listas pueden estar vacías)")
    public MisReservas listar(
            @Parameter(description = "Parte del localizador", example = "IMP-2612")
            @RequestParam(required = false) String localizador,
            @Parameter(hidden = true) Authentication auth) {
        String filtro = localizador == null ? "" : localizador.strip().toUpperCase();
        Instant ahora = reloj.instant();
        List<ReservaDto> todas = reservas.deCliente(usuario(auth)).stream()
                .filter(r -> r.localizador().contains(filtro))
                .toList();
        List<ReservaDto> canceladas = todas.stream().filter(r -> r.estado() == EstadoReserva.CANCELADA).toList();
        List<ReservaDto> activas = todas.stream().filter(r -> r.estado() != EstadoReserva.CANCELADA).toList();
        List<ReservaDto> futuras = activas.stream().filter(r -> r.fin().toInstant().isAfter(ahora))
                .sorted(Comparator.comparing(ReservaDto::inicio)).toList();
        List<ReservaDto> pasadas = activas.stream().filter(r -> !r.fin().toInstant().isAfter(ahora)).toList();
        return new MisReservas(futuras, pasadas, canceladas);
    }

    @GetMapping("/{localizador}")
    @Operation(summary = "Una de mis reservas", description = "Si no existe o es de otro cliente, responde 404.")
    @ApiResponse(responseCode = "200", description = "La reserva")
    @ApiResponse(responseCode = "404", description = "No existe o no es tuya")
    public ReservaDto consultar(@PathVariable String localizador, @Parameter(hidden = true) Authentication auth) {
        return reservas.consultar(localizador, usuario(auth), false);
    }

    @PatchMapping("/{localizador}")
    @Operation(summary = "Cambiar las fechas",
            description = "Comprueba que el espacio está libre en las fechas nuevas y recalcula el precio con las "
                    + "tarifas vigentes; los suplementos mantienen su precio. Con simular=true solo devuelve la "
                    + "diferencia de precio, para enseñarla antes de confirmar. Solo hasta 48 h antes de la entrada. "
                    + "Envía un correo al cliente.")
    @ApiResponse(responseCode = "200", description = "Diferencia de precio y, si no es simulación, la reserva nueva")
    @ApiResponse(responseCode = "404", description = "No existe o no es tuya")
    @ApiResponse(responseCode = "409", description = "El espacio no está libre en las fechas nuevas, o la reserva "
            + "está cancelada")
    @ApiResponse(responseCode = "422", description = "Menos de 48 h para la entrada, fechas no válidas o iguales")
    public ModificacionReserva modificar(@PathVariable String localizador,
            @Parameter(description = "Solo calcular, sin guardar") @RequestParam(defaultValue = "false") boolean simular,
            @RequestBody ModificacionPeticion peticion, @Parameter(hidden = true) Authentication auth) {
        return reservas.modificar(localizador, usuario(auth), false, peticion, simular);
    }

    @PostMapping("/{localizador}/cancelar")
    @Operation(summary = "Cancelar una de mis reservas",
            description = "Con un motivo opcional. Libera el espacio, anula el pago pendiente o reembolsa lo pagado "
                    + "por el mismo método (RF-25) y envía un correo. Solo hasta 48 h antes de la entrada; después, "
                    + "hay que llamar a recepción.")
    @ApiResponse(responseCode = "200", description = "Reserva cancelada")
    @ApiResponse(responseCode = "404", description = "No existe o no es tuya")
    @ApiResponse(responseCode = "409", description = "Ya estaba cancelada")
    @ApiResponse(responseCode = "422", description = "Quedan menos de 48 horas para la entrada")
    public ReservaDto cancelar(@PathVariable String localizador,
            @Valid @RequestBody(required = false) CancelacionPeticion peticion,
            @Parameter(hidden = true) Authentication auth) {
        return reservas.cancelar(localizador, usuario(auth), false, peticion == null ? null : peticion.motivo());
    }

    @GetMapping(value = "/{localizador}/justificante", produces = MediaType.APPLICATION_PDF_VALUE)
    @Operation(summary = "Descargar el justificante (PDF)")
    @ApiResponse(responseCode = "200", description = "Justificante en PDF",
            content = @Content(mediaType = MediaType.APPLICATION_PDF_VALUE))
    @ApiResponse(responseCode = "404", description = "No existe o no es tuya")
    public ResponseEntity<byte[]> justificante(@PathVariable String localizador,
            @Parameter(hidden = true) Authentication auth) {
        Long id = usuario(auth);
        ReservaDto r = reservas.consultar(localizador, id, false);
        return descarga(documentos.justificante(r, perfil.perfil(id)), MediaType.APPLICATION_PDF,
                "justificante-" + r.localizador() + ".pdf");
    }

    @GetMapping(value = "/{localizador}/calendario", produces = "text/calendar")
    @Operation(summary = "Añadir al calendario (.ics)",
            description = "Evento iCalendar con la estancia o el uso de la sala, para importarlo en cualquier calendario.")
    @ApiResponse(responseCode = "200", description = "Evento .ics", content = @Content(mediaType = "text/calendar"))
    @ApiResponse(responseCode = "404", description = "No existe o no es tuya")
    @ApiResponse(responseCode = "409", description = "La reserva está cancelada")
    public ResponseEntity<byte[]> calendario(@PathVariable String localizador,
            @Parameter(hidden = true) Authentication auth) {
        ReservaDto r = reservas.consultar(localizador, usuario(auth), false);
        if (r.estado() == EstadoReserva.CANCELADA) {
            throw new ConflictoException("La reserva " + r.localizador() + " está cancelada.");
        }
        return descarga(documentos.calendario(r), MediaType.parseMediaType("text/calendar;charset=UTF-8"),
                "reserva-" + r.localizador() + ".ics");
    }

    static ResponseEntity<byte[]> descarga(byte[] contenido, MediaType tipo, String fichero) {
        return ResponseEntity.ok()
                .contentType(tipo)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(fichero).build().toString())
                .body(contenido);
    }

    static Long usuario(Authentication auth) {
        return Long.valueOf(auth.getName());
    }
}
