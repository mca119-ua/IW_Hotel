package es.ua.iw.hotel.comun;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import es.ua.iw.hotel.pagos.TpvvException;
import es.ua.iw.hotel.recepcion.BloqueoConflictoException;
import es.ua.iw.hotel.seguridad.CredencialesInvalidasException;
import es.ua.iw.hotel.seguridad.EnlacesAcceso;
import es.ua.iw.hotel.seguridad.EsperaActivacionService;

/**
 * Convierte las excepciones en respuestas application/problem+json (RFC 9457).
 * Todas llevan status, title y detail; los errores de validacion anaden "errores"
 * con el campo y el mensaje de cada uno.
 */
@RestControllerAdvice
public class ManejadorErrores extends ResponseEntityExceptionHandler {

    @ExceptionHandler(RecursoNoEncontradoException.class)
    ProblemDetail noEncontrado(RecursoNoEncontradoException e) {
        return problema(HttpStatus.NOT_FOUND, "Recurso no encontrado", e.getMessage());
    }

    @ExceptionHandler(ConflictoException.class)
    ProblemDetail conflicto(ConflictoException e) {
        return problema(HttpStatus.CONFLICT, "Conflicto con el estado actual", e.getMessage());
    }

    @ExceptionHandler(BloqueoConflictoException.class)
    ProblemDetail bloqueoConflicto(BloqueoConflictoException e) {
        ProblemDetail p = problema(HttpStatus.CONFLICT, "Conflicto con reservas activas", e.getMessage());
        p.setProperty("reservasAfectadas", e.getReservasAfectadas());
        return p;
    }

    @ExceptionHandler(ReglaNegocioException.class)
    ProblemDetail reglaNegocio(ReglaNegocioException e) {
        return problema(HttpStatus.UNPROCESSABLE_CONTENT, "Regla de negocio incumplida", e.getMessage());
    }

    @ExceptionHandler(CredencialesInvalidasException.class)
    ResponseEntity<ProblemDetail> credenciales(CredencialesInvalidasException e) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .body(problema(HttpStatus.UNAUTHORIZED, "No autenticado", e.getMessage()));
    }

    @ExceptionHandler(EnlacesAcceso.EnlaceNoValidoException.class)
    ProblemDetail enlaceNoValido(EnlacesAcceso.EnlaceNoValidoException e) {
        return problema(HttpStatus.GONE, "Enlace no válido", e.getMessage());
    }

    @ExceptionHandler(EsperaActivacionService.EsperaNoValidaException.class)
    ProblemDetail esperaNoValida(EsperaActivacionService.EsperaNoValidaException e) {
        return problema(HttpStatus.GONE, "Registro no válido", e.getMessage());
    }

    @ExceptionHandler(TpvvException.class)
    ProblemDetail tpvv(TpvvException e) {
        return problema(HttpStatus.SERVICE_UNAVAILABLE, "Pago con tarjeta no disponible", e.getMessage());
    }

    @ExceptionHandler(ImagenNoValidaException.class)
    ProblemDetail imagenNoValida(ImagenNoValidaException e) {
        return problema(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Imagen no admitida", e.getMessage());
    }

    @Override
    protected ResponseEntity<Object> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE).body(problema(HttpStatus.CONTENT_TOO_LARGE,
                "Fichero demasiado grande", "La imagen no puede superar los 5 MB."));
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestPart(MissingServletRequestPartException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail p = problema(HttpStatus.BAD_REQUEST, "Datos no válidos",
                "Falta el fichero: envíalo en el campo «" + ex.getRequestPartName() + "» de un multipart/form-data.");
        p.setProperty("errores", List.of(campoYMensaje(ex.getRequestPartName(), "es obligatorio")));
        return ResponseEntity.badRequest().body(p);
    }

    /** Ultima defensa ante restricciones de la BD (unicidad, solapes...) no comprobadas antes. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail integridad(DataIntegrityViolationException e) {
        return problema(HttpStatus.CONFLICT, "Conflicto con el estado actual",
                "La operación incumple una restricción de los datos (valor duplicado, solapado o en uso).");
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<Map<String, String>> errores = ex.getBindingResult().getFieldErrors().stream()
                .map(ManejadorErrores::error)
                .toList();
        ProblemDetail p = problema(HttpStatus.BAD_REQUEST, "Datos no válidos",
                "Revisa los campos indicados en «errores».");
        p.setProperty("errores", errores);
        return ResponseEntity.badRequest().body(p);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<Map<String, String>> errores = ex.getParameterValidationResults().stream()
                .flatMap(r -> r.getResolvableErrors().stream()
                        .map(err -> campoYMensaje(r.getMethodParameter().getParameterName(),
                                err.getDefaultMessage())))
                .toList();
        ProblemDetail p = problema(HttpStatus.BAD_REQUEST, "Datos no válidos",
                "Revisa los parámetros indicados en «errores».");
        p.setProperty("errores", errores);
        return ResponseEntity.badRequest().body(p);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return ResponseEntity.badRequest().body(problema(HttpStatus.BAD_REQUEST, "Cuerpo no válido",
                "El cuerpo de la petición no es un JSON válido o algún valor tiene un formato incorrecto."));
    }

    private static Map<String, String> error(FieldError f) {
        return campoYMensaje(f.getField(), f.getDefaultMessage());
    }

    private static Map<String, String> campoYMensaje(String campo, String mensaje) {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("campo", campo == null ? "" : campo);
        m.put("mensaje", String.valueOf(mensaje));
        return m;
    }

    static ProblemDetail problema(HttpStatus status, String titulo, String detalle) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(status, detalle);
        p.setTitle(titulo);
        return p;
    }
}
