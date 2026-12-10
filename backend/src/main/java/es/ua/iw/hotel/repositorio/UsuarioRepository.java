package es.ua.iw.hotel.repositorio;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.modelo.Usuario;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByEmailIgnoreCase(String email);

    Optional<Usuario> findFirstByTelefono(String telefono);

    List<Usuario> findByRolAndEstadoNotOrderByApellidosAscNombreAsc(Rol rol, EstadoUsuario excluido);
}
