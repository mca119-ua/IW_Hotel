package es.ua.iw.hotel.repositorio;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.modelo.Usuario;
import jakarta.persistence.LockModeType;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByEmailIgnoreCase(String email);

    Optional<Usuario> findFirstByTelefono(String telefono);

    List<Usuario> findByRolAndEstadoNotOrderByApellidosAscNombreAsc(Rol rol, EstadoUsuario excluido);

    /**
     * Los usuarios de un rol, bloqueados hasta que acabe la transaccion. Con los webmasters, evita que dos se
     * desactiven entre si a la vez y no quede ninguno.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Usuario> findByRolOrderById(Rol rol);
}
