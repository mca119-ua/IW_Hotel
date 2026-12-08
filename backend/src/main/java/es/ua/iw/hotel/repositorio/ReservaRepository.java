package es.ua.iw.hotel.repositorio;

import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import es.ua.iw.hotel.modelo.Reserva;

public interface ReservaRepository extends JpaRepository<Reserva, Long> {

    /** Suplementos y pagos se cargan aparte (dos listas a la vez no se pueden traer en la misma consulta). */
    @EntityGraph(attributePaths = { "cliente" })
    Optional<Reserva> findByLocalizador(String localizador);

    boolean existsByLocalizador(String localizador);
}
