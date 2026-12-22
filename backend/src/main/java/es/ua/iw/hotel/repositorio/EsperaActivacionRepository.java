package es.ua.iw.hotel.repositorio;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import es.ua.iw.hotel.modelo.EsperaActivacion;

public interface EsperaActivacionRepository extends JpaRepository<EsperaActivacion, Long> {

    Optional<EsperaActivacion> findByIdentificadorHash(String identificadorHash);

    /** Gasta la espera. Devuelve 0 si otra peticion la ha gastado antes: solo una abre la sesion. */
    @Modifying
    @Query("update EsperaActivacion e set e.usada = true where e.id = :id and e.usada = false")
    int gastar(Long id);

    /** Invalida las esperas anteriores del usuario: solo vale la del ultimo registro. */
    @Modifying
    @Query("update EsperaActivacion e set e.usada = true where e.usuarioId = :usuarioId and e.usada = false")
    int invalidar(Long usuarioId);

    @Modifying
    @Query("delete from EsperaActivacion e where e.caducaEn < :ahora")
    int borrarCaducadas(Instant ahora);
}
