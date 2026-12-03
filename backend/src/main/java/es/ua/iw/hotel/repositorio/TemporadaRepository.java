package es.ua.iw.hotel.repositorio;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import es.ua.iw.hotel.modelo.NivelTemporada;
import es.ua.iw.hotel.modelo.Temporada;

public interface TemporadaRepository extends JpaRepository<Temporada, Long> {

    Optional<Temporada> findByNivel(NivelTemporada nivel);

    List<Temporada> findAllByOrderByIdAsc();
}
