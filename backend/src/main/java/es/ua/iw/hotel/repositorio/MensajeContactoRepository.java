package es.ua.iw.hotel.repositorio;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import es.ua.iw.hotel.modelo.MensajeContacto;

public interface MensajeContactoRepository extends JpaRepository<MensajeContacto, Long> {

    /** Mensajes del formulario de contacto, de mas reciente a mas antiguo. */
    List<MensajeContacto> findAllByOrderByEnviadoEnDescIdDesc();
}
