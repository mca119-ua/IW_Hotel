package es.ua.iw.hotel.contacto;

import java.time.Clock;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.ua.iw.hotel.contacto.dto.MensajeContactoDto;
import es.ua.iw.hotel.contacto.dto.MensajeContactoPeticion;
import es.ua.iw.hotel.modelo.MensajeContacto;
import es.ua.iw.hotel.repositorio.MensajeContactoRepository;

/** Guarda los mensajes del formulario de contacto y los lista para el webmaster (RF-30). */
@Service
public class MensajeContactoService {

    private final MensajeContactoRepository mensajes;
    private final Clock reloj;

    public MensajeContactoService(MensajeContactoRepository mensajes, Clock reloj) {
        this.mensajes = mensajes;
        this.reloj = reloj;
    }

    @Transactional
    public MensajeContactoDto crear(MensajeContactoPeticion peticion) {
        MensajeContacto mensaje = new MensajeContacto(peticion.nombre().strip(), peticion.email().strip(),
                peticion.mensaje().strip(), reloj.instant());
        return MensajeContactoDto.de(mensajes.save(mensaje));
    }

    @Transactional(readOnly = true)
    public List<MensajeContactoDto> listar() {
        return mensajes.findAllByOrderByEnviadoEnDescIdDesc().stream().map(MensajeContactoDto::de).toList();
    }
}
