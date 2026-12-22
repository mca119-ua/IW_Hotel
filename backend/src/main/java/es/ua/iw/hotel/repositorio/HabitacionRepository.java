package es.ua.iw.hotel.repositorio;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import es.ua.iw.hotel.modelo.Habitacion;

public interface HabitacionRepository extends JpaRepository<Habitacion, Long> {

    @EntityGraph(attributePaths = { "espacio", "tipo" })
    List<Habitacion> findAllByOrderByNumeroAsc();

    boolean existsByNumero(int numero);

    boolean existsByNumeroAndIdNot(int numero, Long id);

    boolean existsByTipoId(Long tipoId);
}
