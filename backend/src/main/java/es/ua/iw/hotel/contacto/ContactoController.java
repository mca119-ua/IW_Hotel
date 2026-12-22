package es.ua.iw.hotel.contacto;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import es.ua.iw.hotel.contacto.dto.MensajeContactoDto;
import es.ua.iw.hotel.contacto.dto.MensajeContactoPeticion;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/contacto")
@Tag(name = "Contacto", description = "Mensajes del formulario de contacto (RF-30).")
public class ContactoController {

    private final MensajeContactoService servicio;

    public ContactoController(MensajeContactoService servicio) {
        this.servicio = servicio;
    }

    @PostMapping
    @Operation(summary = "Enviar un mensaje de contacto",
            description = "Público. Exige nombre, correo, mensaje y aceptación de la política de privacidad.")
    @ApiResponse(responseCode = "201", description = "Mensaje recibido y guardado")
    @ApiResponse(responseCode = "400", description = "Datos no válidos (ver «errores»)")
    public ResponseEntity<MensajeContactoDto> enviar(@Valid @RequestBody MensajeContactoPeticion peticion) {
        MensajeContactoDto creado = servicio.crear(peticion);
        return ResponseEntity.status(HttpStatus.CREATED).body(creado);
    }

    @GetMapping
    @Operation(summary = "Listar los mensajes de contacto",
            description = "Solo WEBMASTER. Los mensajes más recientes primero.")
    @ApiResponse(responseCode = "401", description = "Falta el token o no es válido")
    @ApiResponse(responseCode = "403", description = "El token no es de un usuario WEBMASTER")
    public List<MensajeContactoDto> listar() {
        return servicio.listar();
    }
}
