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

    /**
     * Bloquea la reserva hasta el final de la transaccion. Se llama antes de leerla cuando se va a cambiar,
     * cancelar o cobrar, para que dos peticiones a la vez no devuelvan ni cobren dos veces lo mismo.
     */
    @Query(value = "select id from reserva where localizador = :localizador for update", nativeQuery = true)
    Optional<Long> bloquear(String localizador);

    boolean existsByLocalizador(String localizador);

    boolean existsByClienteId(Long clienteId);

    boolean existsByCreadaPorId(Long usuarioId);

    List<Reserva> findByClienteIdOrderByInicioDesc(Long clienteId);

    /** Reservas no canceladas que aun no han terminado: impiden eliminar la cuenta (RF-34). */
    default List<String> localizadoresPendientes(Long clienteId, Instant ahora) {
        return localizadosSinEstado(clienteId, EstadoReserva.CANCELADA, ahora);
    }

    @Query("select r.localizador from Reserva r where r.cliente.id = :clienteId and r.estado <> :excluido "
            + "and r.fin > :ahora order by r.inicio")
    List<String> localizadosSinEstado(Long clienteId, EstadoReserva excluido, Instant ahora);

    /** Reservas activas (confirmadas o con retencion vigente) que se solapan con [desde, hasta) en un espacio. */
    default List<Reserva> findActivasSolapadas(Long espacioId, Instant desde, Instant hasta, Instant ahora) {
        return findActivasSolapadas(espacioId, desde, hasta, ahora, EstadoReserva.CONFIRMADA,
                EstadoReserva.PENDIENTE_PAGO);
    }

    @EntityGraph(attributePaths = { "cliente", "espacio" })
    @Query("select r from Reserva r where r.espacio.id = :espacioId "
            + "and (r.estado = :confirmada or (r.estado = :pendiente and r.retenidaHasta > :ahora)) "
            + "and r.inicio < :hasta and r.fin > :desde order by r.inicio")
    List<Reserva> findActivasSolapadas(Long espacioId, Instant desde, Instant hasta, Instant ahora,
            EstadoReserva confirmada, EstadoReserva pendiente);

    /** Todas las reservas con cliente y creador cargados, para el buscador de recepcion (CU-21, RF-36). */
    @EntityGraph(attributePaths = { "cliente", "creadaPor", "espacio" })
    @Query("select r from Reserva r order by r.inicio desc")
    List<Reserva> findAllParaRecepcion();

    /** Reservas no canceladas que se solapan con un rango [desde, hasta) (panel del dia y alojados). */
    default List<Reserva> findNoCanceladasEnRango(Instant desde, Instant hasta) {
        return findSinEstadoEnRango(desde, hasta, EstadoReserva.CANCELADA);
    }

    @EntityGraph(attributePaths = { "cliente", "creadaPor", "espacio" })
    @Query("select r from Reserva r where r.estado <> :excluido "
            + "and r.inicio < :hasta and r.fin > :desde order by r.inicio")
    List<Reserva> findSinEstadoEnRango(Instant desde, Instant hasta, EstadoReserva excluido);
}
