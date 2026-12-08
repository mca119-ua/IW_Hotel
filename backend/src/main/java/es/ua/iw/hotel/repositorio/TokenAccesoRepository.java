package es.ua.iw.hotel.repositorio;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import es.ua.iw.hotel.modelo.TipoToken;
import es.ua.iw.hotel.modelo.TokenAcceso;

public interface TokenAccesoRepository extends JpaRepository<TokenAcceso, Long> {

    Optional<TokenAcceso> findByTokenHash(String tokenHash);

    /** Invalida los enlaces anteriores del mismo tipo: solo vale el ultimo que se ha enviado. */
    @Modifying
    @Query("update TokenAcceso t set t.usado = true where t.usuarioId = :usuarioId and t.tipo = :tipo and t.usado = false")
    int invalidar(Long usuarioId, TipoToken tipo);

    @Modifying
    @Query("delete from TokenAcceso t where t.usuarioId = :usuarioId")
    int borrarDeUsuario(Long usuarioId);
}
