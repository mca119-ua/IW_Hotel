package es.ua.iw.hotel.repositorio;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import es.ua.iw.hotel.modelo.EstadoPago;
import es.ua.iw.hotel.modelo.Pago;

public interface PagoRepository extends JpaRepository<Pago, Long> {

    interface CobroDudoso {
        String getLocalizador();

        String getFactura();

        Instant getCaducaEn();
    }

    /** Cobros enviados al TPVV de los que aun no se sabe el resultado. */
    default List<CobroDudoso> dudosos() {
        return enviadosAlTpvv(EstadoPago.PENDIENTE);
    }

    @Query("select p.reserva.localizador as localizador, p.facturaTpvv as factura, p.caducaEn as caducaEn "
            + "from Pago p where p.facturaTpvv is not null and p.estado = :estado")
    List<CobroDudoso> enviadosAlTpvv(EstadoPago estado);
}
