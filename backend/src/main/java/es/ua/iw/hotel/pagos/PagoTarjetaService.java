package es.ua.iw.hotel.pagos;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import es.ua.iw.hotel.comun.ConflictoException;
import es.ua.iw.hotel.comun.RecursoNoEncontradoException;
import es.ua.iw.hotel.modelo.EstadoPago;
import es.ua.iw.hotel.modelo.EstadoReserva;
import es.ua.iw.hotel.modelo.MetodoPago;
import es.ua.iw.hotel.modelo.Pago;
import es.ua.iw.hotel.modelo.Reserva;
import es.ua.iw.hotel.pagos.Tpvv.Cobro;
import es.ua.iw.hotel.repositorio.PagoRepository;
import es.ua.iw.hotel.repositorio.ReservaRepository;
import es.ua.iw.hotel.reservas.ReservaService;
import es.ua.iw.hotel.reservas.dto.ReservaDto;

/**
 * Cobro con tarjeta de una reserva retenida (CU-05, RF-15, RF-23). La llamada al TPVV se hace fuera de la
 * transaccion y en tres pasos: se guarda la factura del intento, se cobra y se guarda el resultado. Asi,
 * si algo se corta a medias, con la factura se sabe si se llego a cobrar y nunca se cobra dos veces.
 */
@Service
public class PagoTarjetaService {

    private static final Logger LOG = LoggerFactory.getLogger(PagoTarjetaService.class);
    /** Tiempo tras caducar para dar por no hecho un cobro que el TPVV no conoce. */
    private static final Duration MARGEN = Duration.ofMinutes(1);

    private final Tpvv tpvv;
    private final ReservaRepository reservas;
    private final PagoRepository pagos;
    private final ReservaService servicio;
    private final TramiteDevoluciones devoluciones;
    private final TransactionTemplate tx;
    private final Clock reloj;

    public PagoTarjetaService(Tpvv tpvv, ReservaRepository reservas, PagoRepository pagos, ReservaService servicio,
            TramiteDevoluciones devoluciones, TransactionTemplate tx, Clock reloj) {
        this.tpvv = tpvv;
        this.reservas = reservas;
        this.pagos = pagos;
        this.servicio = servicio;
        this.devoluciones = devoluciones;
        this.tx = tx;
        this.reloj = reloj;
    }

    private record Intento(String localizador, String factura, BigDecimal importe) {
    }

    /** Cobra la reserva. Si la tarjeta se rechaza, la reserva sigue retenida y se puede reintentar en plazo. */
    public ReservaDto pagar(String localizador, Long usuarioId, boolean personal, TarjetaPrueba tarjeta) {
        Intento i = tx.execute(s -> preparar(localizador, usuarioId, personal));
        if (i != null) {
            resolver(i.localizador(), i.factura(), tpvv.cobrar(i.factura(), i.importe(), tarjeta));
        }
        return servicio.consultar(localizador, usuarioId, personal);
    }

    /** Nulo si ya estaba pagada con tarjeta (por ejemplo, al pulsar dos veces). */
    private Intento preparar(String localizador, Long usuarioId, boolean personal) {
        Reserva reserva = servicio.buscarParaCambiar(localizador, usuarioId, personal);
        Pago pago = reserva.pagoActual();
        boolean conTarjeta = pago != null && pago.getMetodo() == MetodoPago.TARJETA_TPVV;
        if (reserva.getEstado() == EstadoReserva.CONFIRMADA) {
            if (conTarjeta && pago.getEstado() == EstadoPago.PAGADO) {
                return null;
            }
            throw new ConflictoException("Esta reserva no está pendiente de un pago con tarjeta.");
        }
        if (reserva.getEstado() == EstadoReserva.CANCELADA || !conTarjeta
                || !reloj.instant().isBefore(reserva.getRetenidaHasta())) {
            throw new ConflictoException("El plazo para pagar ha terminado y el espacio ha quedado libre. "
                    + "Vuelve a reservar.");
        }
        return new Intento(reserva.getLocalizador(), pago.iniciarIntento(), pago.getImporte());
    }

    private void resolver(String localizador, String factura, Cobro cobro) {
        if (Boolean.TRUE.equals(tx.execute(s -> guardarResultado(localizador, factura, cobro)))) {
            devoluciones.tramitarEnSegundoPlano();
        }
    }

    /** Devuelve si hay que devolver el dinero porque la reserva se cancelo mientras se cobraba. */
    private boolean guardarResultado(String localizador, String factura, Cobro cobro) {
        reservas.bloquear(localizador);
        Reserva reserva = reservas.findByLocalizador(localizador)
                .orElseThrow(() -> new RecursoNoEncontradoException("Reserva", localizador));
        Pago pago = reserva.getPagos().stream()
                .filter(p -> factura.equals(p.getFacturaTpvv()) && p.getEstado() == EstadoPago.PENDIENTE)
                .findFirst().orElse(null);
        if (pago == null) {
            return false; // ya lo resolvio otra peticion
        }
        Instant ahora = reloj.instant();
        boolean cancelada = reserva.getEstado() == EstadoReserva.CANCELADA;
        if (cobro.aprobado()) {
            pago.aprobar(cobro.transaccion(), ahora);
            if (!cancelada) {
                servicio.confirmarPagada(reserva);
                return false;
            }
            LOG.warn("Reserva {}: cobrada cuando ya estaba cancelada; se devuelve el pago", localizador);
        } else {
            pago.rechazar();
        }
        if (cancelada) {
            pago.anularPorCancelacion(ahora);
        }
        return cobro.aprobado();
    }

    /** Cobros que se quedaron sin respuesta: se pregunta al TPVV si llegaron a hacerse. */
    @Scheduled(fixedDelayString = "${hotel.pagos.revision-caducidad:PT1M}")
    public void resolverDudosos() {
        for (PagoRepository.CobroDudoso p : pagos.dudosos()) {
            try {
                Optional<Cobro> cobro = tpvv.buscarCobro(p.getFactura());
                if (cobro.isPresent()) {
                    resolver(p.getLocalizador(), p.getFactura(), cobro.get());
                } else if (p.getCaducaEn().plus(MARGEN).isBefore(reloj.instant())) {
                    resolver(p.getLocalizador(), p.getFactura(), new Cobro(false, null));
                }
            } catch (RuntimeException e) {
                LOG.warn("Cobro {} sin resolver: {}", p.getFactura(), e.getMessage());
            }
        }
    }
}
