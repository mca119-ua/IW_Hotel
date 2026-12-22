package es.ua.iw.hotel.repositorio;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import es.ua.iw.hotel.modelo.TemporadaPeriodo;

public interface TemporadaPeriodoRepository extends JpaRepository<TemporadaPeriodo, Long> {

    /** Periodos que tienen al menos un dia dentro de [desde, hasta]. */
    @Query("select p from TemporadaPeriodo p where p.fechaInicio <= :hasta and p.fechaFin >= :desde "
            + "order by p.fechaInicio")
    List<TemporadaPeriodo> findSolapados(LocalDate desde, LocalDate hasta);

    List<TemporadaPeriodo> findAllByOrderByFechaInicioAsc();
}
