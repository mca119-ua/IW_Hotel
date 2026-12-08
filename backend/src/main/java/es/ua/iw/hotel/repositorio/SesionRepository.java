package es.ua.iw.hotel.repositorio;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import es.ua.iw.hotel.modelo.Sesion;

public interface SesionRepository extends JpaRepository<Sesion, Long> {

    Optional<Sesion> findByTokenHash(String tokenHash);

    List<Sesion> findByUsuarioIdAndCerradaEnIsNullOrderByUltimaActividadDesc(Long usuarioId);

    /** Cierra todas las sesiones abiertas del usuario (p. ej. al cambiar la contrasena). */
    @Modifying
    @Query("update Sesion s set s.cerradaEn = :ahora where s.usuarioId = :usuarioId and s.cerradaEn is null")
    int cerrarTodas(Long usuarioId, Instant ahora);
}
