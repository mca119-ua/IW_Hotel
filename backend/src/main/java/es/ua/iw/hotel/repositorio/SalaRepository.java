package es.ua.iw.hotel.repositorio;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import es.ua.iw.hotel.modelo.Sala;

public interface SalaRepository extends JpaRepository<Sala, Long> {

    @EntityGraph(attributePaths = { "espacio", "equipamiento" })
    List<Sala> findAllByOrderByNombreAsc();

    boolean existsByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);
}
