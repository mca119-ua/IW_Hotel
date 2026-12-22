package es.ua.iw.hotel.repositorio;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import es.ua.iw.hotel.modelo.Suplemento;
import es.ua.iw.hotel.modelo.TipoEspacio;

public interface SuplementoRepository extends JpaRepository<Suplemento, Long> {

    List<Suplemento> findAllByOrderByAmbitoAscIdAsc();

    List<Suplemento> findByAmbitoOrderByIdAsc(TipoEspacio ambito);

    boolean existsByAmbitoAndNombreIgnoreCase(TipoEspacio ambito, String nombre);

    boolean existsByAmbitoAndNombreIgnoreCaseAndIdNot(TipoEspacio ambito, String nombre, Long id);
}
