package es.ua.iw.hotel.pagos;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cancela los pagos con tarjeta que no se han completado a tiempo (RF-15). Cada minuto:
 * <ol>
 * <li>los pagos PENDIENTE o RECHAZADO cuyo plazo (caduca_en, 10 min) ha pasado pasan a CANCELADO;</li>
 * <li>sus reservas PENDIENTE_PAGO (y cualquier otra cuya retencion haya caducado) pasan a CANCELADA,
 * con lo que el espacio queda libre. modificada_por queda nulo: el cambio lo hace el sistema.</li>
 * </ol>
 */
@Component
public class CaducidadPagos {

    private static final Logger LOG = LoggerFactory.getLogger(CaducidadPagos.class);

    private static final String SQL_PAGOS = """
            UPDATE pago SET estado = 'CANCELADO'
             WHERE estado IN ('PENDIENTE', 'RECHAZADO') AND caduca_en < now()
            """;

    private static final String SQL_RESERVAS = """
            UPDATE reserva
               SET estado = 'CANCELADA', retenida_hasta = NULL, cancelada_en = now(),
                   modificada_por = NULL, modificada_en = now()
             WHERE estado = 'PENDIENTE_PAGO'
               AND (retenida_hasta < now()
                    OR id IN (SELECT reserva_id FROM pago WHERE estado = 'CANCELADO'))
            """;

    private final JdbcTemplate jdbc;

    public CaducidadPagos(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Scheduled(fixedDelayString = "${hotel.pagos.revision-caducidad:PT1M}")
    @Transactional
    public void cancelarCaducados() {
        int pagos = jdbc.update(SQL_PAGOS);
        int reservas = jdbc.update(SQL_RESERVAS);
        if (pagos > 0 || reservas > 0) {
            LOG.info("Pagos caducados: {} pagos cancelados y {} reservas canceladas", pagos, reservas);
        }
    }
}
