package es.ua.iw.hotel.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;

import es.ua.iw.hotel.modelo.Espacio;

public interface EspacioRepository extends JpaRepository<Espacio, Long> {
}
