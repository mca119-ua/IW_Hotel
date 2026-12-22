package es.ua.iw.hotel.repositorio;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import es.ua.iw.hotel.modelo.TipoHabitacion;

public interface TipoHabitacionRepository extends JpaRepository<TipoHabitacion, Long> {

    List<TipoHabitacion> findAllByOrderByIdAsc();

    boolean existsByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);
}
