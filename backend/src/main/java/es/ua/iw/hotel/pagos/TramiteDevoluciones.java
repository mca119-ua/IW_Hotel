package es.ua.iw.hotel.pagos;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import es.ua.iw.hotel.modelo.Devolucion;
import es.ua.iw.hotel.repositorio.DevolucionRepository;
import es.ua.iw.hotel.repositorio.ReservaRepository;
import es.ua.iw.hotel.reservas.AvisoReserva;

/**
 * Envia al TPVV las devoluciones de los pagos con tarjeta (RF-25). Se guardan como pendientes con la
 * cancelacion o el cambio de fechas y se tramitan despues; si el TPVV falla, se reintenta cada minuto.
 */
@Component
public class TramiteDevoluciones {

    private static final Logger LOG = LoggerFactory.getLogger(TramiteDevoluciones.class);

    private final Tpvv tpvv;
    private final DevolucionRepository devoluciones;
    private final ReservaRepository reservas;
    private final TransactionTemplate tx;
    private final Clock reloj;
    private final ReentrantLock turno = new ReentrantLock();

    public TramiteDevoluciones(Tpvv tpvv, DevolucionRepository devoluciones, ReservaRepository reservas,
            TransactionTemplate tx, Clock reloj) {
        this.tpvv = tpvv;
        this.devoluciones = devoluciones;
        this.reservas = reservas;
        this.tx = tx;
        this.reloj = reloj;
    }

    private record Datos(Long pagoId, String localizador, String transaccion, BigDecimal importe, String solicitud) {
    }

    /** Al cancelar o cambiar las fechas, cuando ya se ha guardado. No hace esperar a quien lo ha pedido. */
    @TransactionalEventListener
    public void alGuardar(AvisoReserva aviso) {
        if (aviso.tipo() != AvisoReserva.Tipo.CONFIRMADA) {
            tramitarEnSegundoPlano();
        }
    }

    void tramitarEnSegundoPlano() {
        Thread.ofVirtual().name("devoluciones-tpvv").start(this::tramitar);
    }

    @Scheduled(fixedDelayString = "${hotel.pagos.revision-caducidad:PT1M}")
    public void tramitar() {
        turno.lock();
        try {
            Set<Long> conFallo = new HashSet<>(); // el TPVV admite una sola devolucion pendiente por pago
            for (Long id : devoluciones.idsPendientes()) {
                Datos d = tx.execute(s -> datos(id));
                if (d == null || conFallo.contains(d.pagoId())) {
                    continue;
                }
                try {
                    tramitar(id, d);
                } catch (RuntimeException e) {
                    conFallo.add(d.pagoId());
                    LOG.warn("Devolución {} de la reserva {} sin completar, se reintentará: {}", id, d.localizador(),
                            e.getMessage());
                }
            }
        } finally {
            turno.unlock();
        }
    }

    private void tramitar(Long id, Datos d) {
        String solicitud = d.solicitud();
        if (solicitud == null) {
            solicitud = tpvv.pedirDevolucion(d.transaccion(), d.importe(), "Reserva " + d.localizador());
            guardarSolicitud(id, solicitud);
        }
        if (!tpvv.completarDevolucion(solicitud)) {
            guardarSolicitud(id, null);
            throw new TpvvException("la solicitud " + solicitud + " se rechazó en el TPVV");
        }
        tx.executeWithoutResult(s -> {
            reservas.bloquear(d.localizador());
            devoluciones.findById(id).ifPresent(x -> x.completar(reloj.instant()));
        });
    }

    private Datos datos(Long id) {
        return devoluciones.findById(id).filter(Devolucion::isPendiente)
                .map(x -> new Datos(x.getPago().getId(), x.getPago().getReserva().getLocalizador(),
                        x.getPago().getReferenciaTpvv(), x.getImporte(), x.getSolicitudTpvv()))
                .orElse(null);
    }

    private void guardarSolicitud(Long id, String solicitud) {
        tx.executeWithoutResult(s -> devoluciones.findById(id).ifPresent(x -> x.setSolicitudTpvv(solicitud)));
    }
}
