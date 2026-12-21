package es.ua.iw.hotel.informes;

import java.time.LocalDate;
import java.util.Locale;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import es.ua.iw.hotel.comun.RecursoNoEncontradoException;
import es.ua.iw.hotel.informes.dto.InformeIngresos;
import es.ua.iw.hotel.informes.dto.InformeOcupacion;
import es.ua.iw.hotel.informes.dto.InformeReservas;
import es.ua.iw.hotel.informes.dto.InformeResumen;
import es.ua.iw.hotel.informes.dto.InformeSalas;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Pattern;

/** Informes agregados y su exportacion, solo para el webmaster (la autorizacion esta en SeguridadConfig). */
@RestController
@RequestMapping("/api/v1/informes")
@Tag(name = "Informes", description = "Informes agregados del webmaster: reservas, ocupación, ingresos y uso de salas, "
        + "por rango de fechas y sin datos personales (CU-12 a CU-14, RF-09, RF-38).")
@ApiResponse(responseCode = "400", description = "Algún parámetro no tiene el formato correcto")
@ApiResponse(responseCode = "422", description = "«desde» es posterior a «hasta» o el rango supera 366 días")
public class InformesController {

    private static final MediaType CSV = MediaType.parseMediaType("text/csv;charset=UTF-8");
    private static final String DESDE = "Primer día del rango. Por defecto, el primero del mes de «hasta» o del mes "
            + "en curso";
    private static final String HASTA = "Último día del rango, incluido. Por defecto, el último del mes de «desde» o "
            + "del mes en curso";
    private static final String AGRUPACION = "Detalle de la evolución (porPeriodo): por día o por mes";

    private final InformesService informes;
    private final ExportadorInformes exportador;

    public InformesController(InformesService informes, ExportadorInformes exportador) {
        this.informes = informes;
        this.exportador = exportador;
    }

    @GetMapping("/resumen")
    @Operation(summary = "Resumen del panel del webmaster",
            description = "Ingresos, ocupación, número de reservas y uso de salas del rango (RF-13).")
    @ApiResponse(responseCode = "200", description = "Indicadores del rango")
    public InformeResumen informeResumen(
            @Parameter(description = DESDE, example = "2026-11-01") @RequestParam(required = false) LocalDate desde,
            @Parameter(description = HASTA, example = "2026-11-30") @RequestParam(required = false) LocalDate hasta) {
        return informes.resumen(informes.rango(desde, hasta));
    }

    @GetMapping("/reservas")
    @Operation(summary = "Informe de reservas",
            description = "Reservas hechas en el rango por estado, origen, tipo de espacio y día o mes (CU-12).")
    @ApiResponse(responseCode = "200", description = "Reservas agregadas")
    public InformeReservas informeReservas(
            @Parameter(description = DESDE, example = "2026-11-01") @RequestParam(required = false) LocalDate desde,
            @Parameter(description = HASTA, example = "2026-11-30") @RequestParam(required = false) LocalDate hasta,
            @Parameter(description = AGRUPACION) @RequestParam(defaultValue = "DIA") Agrupacion agrupacion) {
        return informes.reservas(informes.rango(desde, hasta), agrupacion);
    }

    @GetMapping("/ocupacion")
    @Operation(summary = "Informe de ocupación",
            description = "Noches ocupadas sobre disponibles, por día o mes, tipo de habitación y planta. Las "
                    + "habitaciones bloqueadas se descuentan del total (CU-13, RF-38).")
    @ApiResponse(responseCode = "200", description = "Ocupación de las habitaciones")
    public InformeOcupacion informeOcupacion(
            @Parameter(description = DESDE, example = "2026-11-01") @RequestParam(required = false) LocalDate desde,
            @Parameter(description = HASTA, example = "2026-11-30") @RequestParam(required = false) LocalDate hasta,
            @Parameter(description = AGRUPACION) @RequestParam(defaultValue = "DIA") Agrupacion agrupacion) {
        return informes.ocupacion(informes.rango(desde, hasta), agrupacion);
    }

    @GetMapping("/ingresos")
    @Operation(summary = "Informe de ingresos",
            description = "Cobrado, devuelto y neto por mes y por método de pago, comparado con las mismas fechas del "
                    + "año anterior (CU-14). No cuenta los pagos pendientes, rechazados ni cancelados.")
    @ApiResponse(responseCode = "200", description = "Ingresos por mes y método")
    public InformeIngresos informeIngresos(
            @Parameter(description = DESDE, example = "2026-01-01") @RequestParam(required = false) LocalDate desde,
            @Parameter(description = HASTA, example = "2026-12-31") @RequestParam(required = false) LocalDate hasta) {
        return informes.ingresos(informes.rango(desde, hasta));
    }

    @GetMapping("/salas")
    @Operation(summary = "Informe de uso de salas",
            description = "Horas reservadas, ocupación e ingresos por sala y por día o mes (CU-14).")
    @ApiResponse(responseCode = "200", description = "Uso de las salas")
    public InformeSalas informeSalas(
            @Parameter(description = DESDE, example = "2026-11-01") @RequestParam(required = false) LocalDate desde,
            @Parameter(description = HASTA, example = "2026-11-30") @RequestParam(required = false) LocalDate hasta,
            @Parameter(description = AGRUPACION) @RequestParam(defaultValue = "DIA") Agrupacion agrupacion) {
        return informes.salas(informes.rango(desde, hasta), agrupacion);
    }

    @GetMapping("/{tipo}/export")
    @Operation(summary = "Exportar un informe (CSV o PDF)",
            description = "Descarga el informe con los mismos filtros que su consulta (HU-25). El CSV va en UTF-8, "
                    + "separado por punto y coma y con coma decimal.")
    @ApiResponse(responseCode = "200", description = "Fichero con el informe", content = {
            @Content(mediaType = "text/csv", schema = @Schema(type = "string")),
            @Content(mediaType = MediaType.APPLICATION_PDF_VALUE, schema = @Schema(type = "string", format = "binary")) })
    @ApiResponse(responseCode = "404", description = "No existe ese informe")
    public ResponseEntity<byte[]> exportarInforme(
            @Parameter(description = "Informe", schema = @Schema(allowableValues = {
                    "resumen", "reservas", "ocupacion", "ingresos", "salas" })) @PathVariable String tipo,
            @Parameter(description = "Formato del fichero", schema = @Schema(allowableValues = { "csv", "pdf" }))
            @RequestParam @Pattern(regexp = "(?i)csv|pdf", message = "debe ser csv o pdf") String formato,
            @Parameter(description = DESDE, example = "2026-11-01") @RequestParam(required = false) LocalDate desde,
            @Parameter(description = HASTA, example = "2026-11-30") @RequestParam(required = false) LocalDate hasta,
            @Parameter(description = AGRUPACION + ". Sin efecto en resumen e ingresos")
            @RequestParam(defaultValue = "DIA") Agrupacion agrupacion) {
        RangoFechas rango = informes.rango(desde, hasta);
        DocumentoInforme documento = switch (tipo) {
            case "resumen" -> DocumentoInforme.de(informes.resumen(rango));
            case "reservas" -> DocumentoInforme.de(informes.reservas(rango, agrupacion));
            case "ocupacion" -> DocumentoInforme.de(informes.ocupacion(rango, agrupacion));
            case "ingresos" -> DocumentoInforme.de(informes.ingresos(rango));
            case "salas" -> DocumentoInforme.de(informes.salas(rango, agrupacion));
            default -> throw new RecursoNoEncontradoException("Informe", tipo);
        };
        String extension = formato.toLowerCase(Locale.ROOT);
        boolean pdf = extension.equals("pdf");
        String fichero = "informe-" + tipo + "-" + rango.desde() + "-a-" + rango.hasta() + "." + extension;
        return ResponseEntity.ok()
                .contentType(pdf ? MediaType.APPLICATION_PDF : CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(fichero).build().toString())
                .body(pdf ? exportador.pdf(documento, rango) : exportador.csv(documento, rango));
    }
}
