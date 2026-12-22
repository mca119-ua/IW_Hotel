package es.ua.iw.hotel.informes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import es.ua.iw.hotel.disponibilidad.CalculadoraPrecios;
import es.ua.iw.hotel.modelo.EstadoReserva;
import es.ua.iw.hotel.modelo.MetodoPago;
import es.ua.iw.hotel.modelo.OrigenReserva;
import es.ua.iw.hotel.modelo.TipoEspacio;

/**
 * Consultas agregadas de los informes (CU-12 a CU-14). La base de datos hace las cuentas y devuelve como
 * mucho unas pocas filas por dia; nunca se cargan reservas ni se leen datos de clientes (RF-38).
 * Los dias y los meses son los de la zona del hotel (Europe/Madrid).
 */
@Repository
public class InformesRepository {

    /** Reservas hechas (creadas) cada dia. */
    private static final String SQL_RESERVAS = """
            SELECT CAST(r.creada_en AT TIME ZONE 'Europe/Madrid' AS date) AS dia,
                   r.estado, r.origen, e.tipo, count(*) AS total
              FROM reserva r
              JOIN espacio e ON e.id = r.espacio_id
             WHERE r.creada_en >= :inicio AND r.creada_en < :fin
             GROUP BY 1, 2, 3, 4
             ORDER BY 1
            """;

    /**
     * Habitaciones totales, ocupadas y bloqueadas cada noche, por tipo y planta.
     * La noche del dia D va de las 15:00 de D a las 12:00 de D+1. Una habitacion esta bloqueada esa noche si
     * algun bloqueo la pisa, igual que en la disponibilidad (RF-01); un bloqueo liberado cuenta solo hasta que
     * se libero. Las habitaciones desactivadas solo cuentan las noches en que estuvieron ocupadas.
     */
    private static final String SQL_OCUPACION = """
            WITH noches AS (
                SELECT CAST(g AS date) AS noche
                  FROM generate_series(CAST(:desde AS timestamp), CAST(:hasta AS timestamp), INTERVAL '1 day') g
            ), ocupadas AS (
                SELECT DISTINCT r.espacio_id, n.noche
                  FROM reserva r
                  JOIN habitacion h ON h.espacio_id = r.espacio_id
                  JOIN noches n ON n.noche >= CAST(r.inicio AT TIME ZONE 'Europe/Madrid' AS date)
                               AND n.noche <  CAST(r.fin    AT TIME ZONE 'Europe/Madrid' AS date)
                 WHERE r.estado = 'CONFIRMADA' AND r.inicio < :fin AND r.fin > :inicio
            ), bloqueadas AS (
                SELECT DISTINCT b.espacio_id, n.noche
                  FROM bloqueo b
                  JOIN habitacion h ON h.espacio_id = b.espacio_id
                  JOIN noches n ON b.desde < (n.noche + 1 + TIME '12:00') AT TIME ZONE 'Europe/Madrid'
                               AND LEAST(b.hasta, b.liberado_en) > (n.noche + TIME '15:00') AT TIME ZONE 'Europe/Madrid'
                 WHERE b.liberado_en IS NULL OR b.liberado_en > b.desde
            )
            SELECT n.noche, t.nombre AS tipo, h.planta,
                   count(*) AS total,
                   count(o.noche) AS ocupadas,
                   count(b.noche) FILTER (WHERE o.noche IS NULL) AS bloqueadas
              FROM noches n
             CROSS JOIN habitacion h
              JOIN espacio e         ON e.id = h.espacio_id
              JOIN tipo_habitacion t ON t.id = h.tipo_id
              LEFT JOIN ocupadas o   ON o.espacio_id = h.espacio_id AND o.noche = n.noche
              LEFT JOIN bloqueadas b ON b.espacio_id = h.espacio_id AND b.noche = n.noche
             WHERE e.activo OR o.noche IS NOT NULL
             GROUP BY n.noche, t.nombre, h.planta
             ORDER BY n.noche, t.nombre, h.planta
            """;

    /**
     * Dinero cobrado y devuelto cada mes. Un pago REEMBOLSADO se cobro en su fecha y se devolvio al cancelar la
     * reserva, asi que suma en un mes y resta en el otro. Lo devuelto antes por cambiar las fechas (devolucion)
     * resta en su propia fecha y no se cuenta otra vez al cancelar. Lo que el TPVV aun no ha devuelto no resta. Los demas estados no son ingresos.
     */
    private static final String SQL_INGRESOS = """
            SELECT to_char(m.fecha AT TIME ZONE 'Europe/Madrid', 'YYYY-MM') AS mes, m.metodo,
                   sum(m.cobrado) AS cobrado, sum(m.devuelto) AS devuelto
              FROM (SELECT p.fecha, p.metodo, p.importe AS cobrado, 0 AS devuelto
                      FROM pago p
                     WHERE p.estado IN ('PAGADO', 'REEMBOLSADO')
                    UNION ALL
                    SELECT COALESCE(r.cancelada_en, p.fecha), p.metodo, 0,
                           p.importe - (SELECT COALESCE(sum(d.importe), 0) FROM devolucion d WHERE d.pago_id = p.id)
                      FROM pago p
                      JOIN reserva r ON r.id = p.reserva_id
                     WHERE p.estado = 'REEMBOLSADO'
                    UNION ALL
                    SELECT d.fecha, p.metodo, 0, d.importe
                      FROM devolucion d
                      JOIN pago p ON p.id = d.pago_id
                     WHERE NOT d.pendiente) m
             WHERE m.fecha >= :inicio AND m.fecha < :fin
             GROUP BY 1, 2
             ORDER BY 1, 2
            """;

    /**
     * Uso de cada sala cada dia. El dia completo cuenta como :jornada horas, las mismas que se cobran (RF-17), y
     * esa es tambien la jornada disponible de una sala, de la que se descuentan las horas bloqueadas.
     */
    private static final String SQL_SALAS = """
            WITH dias AS (
                SELECT CAST(g AS date) AS dia,
                       g AT TIME ZONE 'Europe/Madrid' AS empieza,
                       (g + INTERVAL '1 day') AT TIME ZONE 'Europe/Madrid' AS acaba
                  FROM generate_series(CAST(:desde AS timestamp), CAST(:hasta AS timestamp), INTERVAL '1 day') g
            ), uso AS (
                SELECT u.espacio_id, CAST(u.ini AS date) AS dia, count(*) AS reservas,
                       sum(CASE WHEN CAST(u.fin AS date) > CAST(u.ini AS date) THEN :jornada
                                ELSE EXTRACT(EPOCH FROM u.fin - u.ini) / 3600 END) AS horas,
                       sum(u.pagado) AS ingresos
                  FROM (SELECT r.espacio_id,
                               r.inicio AT TIME ZONE 'Europe/Madrid' AS ini,
                               r.fin    AT TIME ZONE 'Europe/Madrid' AS fin,
                               (SELECT COALESCE(sum(p.importe - (SELECT COALESCE(sum(d.importe), 0)
                                                                   FROM devolucion d WHERE d.pago_id = p.id)), 0)
                                  FROM pago p
                                 WHERE p.reserva_id = r.id AND p.estado = 'PAGADO') AS pagado
                          FROM reserva r
                          JOIN sala s ON s.espacio_id = r.espacio_id
                         WHERE r.estado = 'CONFIRMADA' AND r.inicio >= :inicio AND r.inicio < :fin) u
                 GROUP BY 1, 2
            ), bloqueadas AS (
                SELECT b.espacio_id, d.dia,
                       sum(EXTRACT(EPOCH FROM LEAST(b.hasta, b.liberado_en, d.acaba)
                                              - GREATEST(b.desde, d.empieza)) / 3600) AS horas
                  FROM bloqueo b
                  JOIN sala s ON s.espacio_id = b.espacio_id
                  JOIN dias d ON b.desde < d.acaba AND LEAST(b.hasta, b.liberado_en) > d.empieza
                 WHERE b.liberado_en IS NULL OR b.liberado_en > b.desde
                 GROUP BY 1, 2
            )
            SELECT d.dia, s.nombre AS sala,
                   COALESCE(u.reservas, 0) AS reservas,
                   COALESCE(u.horas, 0) AS horas,
                   LEAST(COALESCE(u.horas, 0), :jornada) AS horas_jornada,
                   GREATEST(:jornada - LEAST(COALESCE(b.horas, 0), :jornada),
                            LEAST(COALESCE(u.horas, 0), :jornada)) AS disponibles,
                   COALESCE(u.ingresos, 0) AS ingresos
              FROM dias d
             CROSS JOIN sala s
              JOIN espacio e         ON e.id = s.espacio_id
              LEFT JOIN uso u        ON u.espacio_id = s.espacio_id AND u.dia = d.dia
              LEFT JOIN bloqueadas b ON b.espacio_id = s.espacio_id AND b.dia = d.dia
             WHERE e.activo OR u.dia IS NOT NULL
             ORDER BY d.dia, s.nombre
            """;

    record FilaReservas(LocalDate dia, EstadoReserva estado, OrigenReserva origen, TipoEspacio tipo, long total) {
    }

    /** Las bloqueadas no incluyen las ocupadas: total - bloqueadas nunca es menor que ocupadas. */
    record FilaOcupacion(LocalDate noche, String tipo, int planta, long total, long ocupadas, long bloqueadas) {
    }

    /** @param mes en formato {@code AAAA-MM} */
    record FilaIngresos(String mes, MetodoPago metodo, BigDecimal cobrado, BigDecimal devuelto) {
    }

    /**
     * @param horas        horas reservadas
     * @param horasJornada las mismas, sin pasar de la jornada de ese dia: con ellas se calcula el porcentaje de uso
     * @param disponibles  jornada menos las horas bloqueadas
     */
    record FilaSala(LocalDate dia, String sala, long reservas, BigDecimal horas, BigDecimal horasJornada,
            BigDecimal disponibles, BigDecimal ingresos) {
    }

    private final NamedParameterJdbcTemplate jdbc;

    public InformesRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    List<FilaReservas> reservas(RangoFechas rango) {
        return jdbc.query(SQL_RESERVAS, parametros(rango), (rs, i) -> new FilaReservas(
                rs.getObject("dia", LocalDate.class), EstadoReserva.valueOf(rs.getString("estado")),
                OrigenReserva.valueOf(rs.getString("origen")), TipoEspacio.valueOf(rs.getString("tipo")),
                rs.getLong("total")));
    }

    List<FilaOcupacion> ocupacion(RangoFechas rango) {
        return jdbc.query(SQL_OCUPACION, parametros(rango), (rs, i) -> new FilaOcupacion(
                rs.getObject("noche", LocalDate.class), rs.getString("tipo"), rs.getInt("planta"),
                rs.getLong("total"), rs.getLong("ocupadas"), rs.getLong("bloqueadas")));
    }

    List<FilaIngresos> ingresos(RangoFechas rango) {
        return jdbc.query(SQL_INGRESOS, parametros(rango), (rs, i) -> new FilaIngresos(rs.getString("mes"),
                MetodoPago.valueOf(rs.getString("metodo")), rs.getBigDecimal("cobrado"),
                rs.getBigDecimal("devuelto")));
    }

    List<FilaSala> salas(RangoFechas rango) {
        return jdbc.query(SQL_SALAS, parametros(rango), (rs, i) -> new FilaSala(
                rs.getObject("dia", LocalDate.class), rs.getString("sala"), rs.getLong("reservas"),
                rs.getBigDecimal("horas"), rs.getBigDecimal("horas_jornada"), rs.getBigDecimal("disponibles"),
                rs.getBigDecimal("ingresos")));
    }

    private static MapSqlParameterSource parametros(RangoFechas rango) {
        return new MapSqlParameterSource()
                .addValue("desde", rango.desde()).addValue("hasta", rango.hasta())
                .addValue("inicio", rango.inicio()).addValue("fin", rango.fin())
                .addValue("jornada", CalculadoraPrecios.HORAS_DIA_COMPLETO);
    }
}
