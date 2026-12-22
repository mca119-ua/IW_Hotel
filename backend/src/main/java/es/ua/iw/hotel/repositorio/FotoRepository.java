package es.ua.iw.hotel.repositorio;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import es.ua.iw.hotel.modelo.Foto;

public interface FotoRepository extends JpaRepository<Foto, Long> {

    List<Foto> findByEspacioIdInOrderByOrdenAscIdAsc(Collection<Long> espacioIds);

    List<Foto> findByInstalacionIdInOrderByOrdenAscIdAsc(Collection<Long> instalacionIds);
}
