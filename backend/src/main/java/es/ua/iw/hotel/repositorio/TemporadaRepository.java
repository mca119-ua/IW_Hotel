package es.ua.iw.hotel.repositorio;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import es.ua.iw.hotel.modelo.Temporada;

public interface TemporadaRepository extends JpaRepository<Temporada, Long> {

    /** Temporadas que tienen al menos un dia dentro de [desde, hasta]. */
    @Query("select t from Temporada t where t.fechaInicio <= :hasta and t.fechaFin >= :desde order by t.fechaInicio")
    List<Temporada> findSolapadas(LocalDate desde, LocalDate hasta);

    List<Temporada> findAllByOrderByFechaInicioAsc();
}
