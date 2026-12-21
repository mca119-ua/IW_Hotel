package es.ua.iw.hotel.repositorio;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import es.ua.iw.hotel.modelo.Devolucion;

public interface DevolucionRepository extends JpaRepository<Devolucion, Long> {

    /** Devoluciones que falta tramitar en el TPVV, de la mas antigua a la mas reciente (RF-25). */
    @Query("select d.id from Devolucion d where d.pendiente = true order by d.id")
    List<Long> idsPendientes();
}
