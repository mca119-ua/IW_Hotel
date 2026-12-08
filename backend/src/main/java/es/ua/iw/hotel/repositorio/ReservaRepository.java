package es.ua.iw.hotel.repositorio;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import es.ua.iw.hotel.modelo.EstadoReserva;
import es.ua.iw.hotel.modelo.Reserva;

public interface ReservaRepository extends JpaRepository<Reserva, Long> {

    /** Suplementos y pagos se cargan aparte (dos listas a la vez no se pueden traer en la misma consulta). */
    @EntityGraph(attributePaths = { "cliente" })
    Optional<Reserva> findByLocalizador(String localizador);

    boolean existsByLocalizador(String localizador);

    List<Reserva> findByClienteIdOrderByInicioDesc(Long clienteId);

    /** Reservas no canceladas que aun no han terminado: impiden eliminar la cuenta (RF-34). */
    default List<String> localizadoresPendientes(Long clienteId, Instant ahora) {
        return localizadosSinEstado(clienteId, EstadoReserva.CANCELADA, ahora);
    }

    @Query("select r.localizador from Reserva r where r.cliente.id = :clienteId and r.estado <> :excluido "
            + "and r.fin > :ahora order by r.inicio")
    List<String> localizadosSinEstado(Long clienteId, EstadoReserva excluido, Instant ahora);
}
