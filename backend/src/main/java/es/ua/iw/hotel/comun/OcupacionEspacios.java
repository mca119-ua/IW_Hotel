package es.ua.iw.hotel.comun;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Consultas sobre bloqueos y reservas que necesita el catalogo. Se hacen con SQL porque
 * las reservas y los bloqueos tienen su propio bloque de implementacion.
 */
@Component
public class OcupacionEspacios {

    /**
     * Ocupan un espacio: los bloqueos activos (RF-01), las reservas confirmadas y las
     * pendientes de pago cuya retencion de 10 minutos no ha caducado (RF-02, RF-15).
     */
    private static final String SQL_OCUPADOS = """
            SELECT espacio_id FROM bloqueo
             WHERE liberado_en IS NULL AND desde < :fin AND hasta > :inicio
            UNION
            SELECT espacio_id FROM reserva
             WHERE (estado = 'CONFIRMADA' OR (estado = 'PENDIENTE_PAGO' AND retenida_hasta > now()))
               AND inicio < :fin AND fin > :inicio
               AND id <> :excluida
            """;

    private static final String SQL_TIENE_HISTORIA = """
            SELECT EXISTS (SELECT 1 FROM reserva WHERE espacio_id = :id)
                OR EXISTS (SELECT 1 FROM bloqueo WHERE espacio_id = :id)
            """;

    private static final String SQL_BLOQUEAR = "SELECT id FROM espacio WHERE id IN (:ids) ORDER BY id FOR UPDATE";

    private static final String SQL_SUPLEMENTO_USADO =
            "SELECT EXISTS (SELECT 1 FROM reserva_suplemento WHERE suplemento_id = :id)";

    private final NamedParameterJdbcTemplate jdbc;

    public OcupacionEspacios(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Ids de los espacios que no se pueden reservar en algun momento de [inicio, fin). */
    public Set<Long> ocupados(OffsetDateTime inicio, OffsetDateTime fin) {
        return ocupados(inicio, fin, null);
    }

    /**
     * Igual, sin contar una reserva: al cambiar sus fechas, la propia reserva no ocupa su espacio (CU-15).
     */
    public Set<Long> ocupados(OffsetDateTime inicio, OffsetDateTime fin, Long reservaExcluida) {
        var params = new MapSqlParameterSource().addValue("inicio", inicio).addValue("fin", fin)
                .addValue("excluida", reservaExcluida == null ? -1L : reservaExcluida);
        return new HashSet<>(jdbc.queryForList(SQL_OCUPADOS, params, Long.class));
    }

    /**
     * Bloquea las filas de esos espacios hasta el final de la transaccion. Quien vaya a crear una reserva
     * o un bloqueo debe llamarlo antes de comprobar la ocupacion: asi dos peticiones a la vez sobre el
     * mismo espacio se esperan y la segunda ya ve la primera (RF-01, RF-02). Se bloquean en orden de id
     * para que dos transacciones no se esperen mutuamente.
     */
    public void bloquear(Collection<Long> espacioIds) {
        if (!espacioIds.isEmpty()) {
            jdbc.queryForList(SQL_BLOQUEAR, new MapSqlParameterSource("ids", espacioIds), Long.class);
        }
    }

    /** Si el espacio tiene reservas o bloqueos (de cualquier fecha): entonces no se borra, se desactiva (RF-28). */
    public boolean tieneReservasOBloqueos(Long espacioId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(SQL_TIENE_HISTORIA,
                new MapSqlParameterSource("id", espacioId), Boolean.class));
    }

    public boolean suplementoUsadoEnReservas(Long suplementoId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(SQL_SUPLEMENTO_USADO,
                new MapSqlParameterSource("id", suplementoId), Boolean.class));
    }
}
