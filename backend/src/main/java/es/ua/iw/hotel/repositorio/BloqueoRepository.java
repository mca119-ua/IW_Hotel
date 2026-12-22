package es.ua.iw.hotel.repositorio;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import es.ua.iw.hotel.modelo.Bloqueo;

public interface BloqueoRepository extends JpaRepository<Bloqueo, Long> {

    boolean existsByCreadoPorId(Long usuarioId);

    @EntityGraph(attributePaths = { "espacio", "creadoPor" })
    Optional<Bloqueo> findByIdAndLiberadoEnIsNull(Long id);

    @EntityGraph(attributePaths = { "espacio", "creadoPor" })
    @Query("select b from Bloqueo b where b.espacio.id = :espacioId and b.liberadoEn is null "
            + "and b.desde < :hasta and b.hasta > :desde order by b.desde")
    List<Bloqueo> findActivosSolapados(Long espacioId, Instant desde, Instant hasta);

    @EntityGraph(attributePaths = { "espacio", "creadoPor" })
    @Query("select b from Bloqueo b where b.liberadoEn is null "
            + "and b.desde < :hasta and b.hasta > :desde order by b.desde")
    List<Bloqueo> findActivosEnRango(Instant desde, Instant hasta);
}
