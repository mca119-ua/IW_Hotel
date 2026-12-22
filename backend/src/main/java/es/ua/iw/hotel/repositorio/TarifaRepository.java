package es.ua.iw.hotel.repositorio;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import es.ua.iw.hotel.modelo.Tarifa;

public interface TarifaRepository extends JpaRepository<Tarifa, Long> {

    List<Tarifa> findByTipoHabitacionIdIn(Collection<Long> tipoHabitacionIds);

    List<Tarifa> findBySalaIdIn(Collection<Long> salaIds);

    List<Tarifa> findAllByOrderByIdAsc();
}
