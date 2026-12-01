package es.ua.iw.hotel.repositorio;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import es.ua.iw.hotel.modelo.Instalacion;

public interface InstalacionRepository extends JpaRepository<Instalacion, Long> {

    List<Instalacion> findAllByOrderByOrdenAscIdAsc();
}
