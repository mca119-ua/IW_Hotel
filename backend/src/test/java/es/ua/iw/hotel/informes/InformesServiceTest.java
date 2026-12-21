package es.ua.iw.hotel.informes;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;

import org.assertj.core.groups.Tuple;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import es.ua.iw.hotel.disponibilidad.PeriodoReserva;
import es.ua.iw.hotel.informes.dto.InformeIngresos;
import es.ua.iw.hotel.informes.dto.InformeIngresos.IngresosMes;
import es.ua.iw.hotel.informes.dto.InformeIngresos.IngresosMetodo;
import es.ua.iw.hotel.informes.dto.InformeOcupacion;
import es.ua.iw.hotel.informes.dto.InformeOcupacion.LineaOcupacion;
import es.ua.iw.hotel.informes.dto.InformeReservas;
import es.ua.iw.hotel.informes.dto.InformeReservas.DesgloseReservas;
import es.ua.iw.hotel.informes.dto.InformeResumen;
import es.ua.iw.hotel.informes.dto.InformeSalas;
import es.ua.iw.hotel.informes.dto.InformeSalas.LineaSala;
import es.ua.iw.hotel.modelo.MetodoPago;

/**
 * Cuentas de los informes sobre PostgreSQL (#62), porque se hacen en SQL: noviembre de 2026 con reservas
 * confirmadas, canceladas y pendientes de pago, bloqueos activos y liberados, y pagos en todos los estados.
 * Necesita Docker; sin el, estas pruebas se omiten.
 */
@Testcontainers(disabledWithoutDocker = true)
class InformesServiceTest {

    @Container
    private static final PostgreSQLContainer BD = new PostgreSQLContainer("postgres:17");

    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-11-20T11:00:00Z"), PeriodoReserva.ZONA_HOTEL);
    private static final RangoFechas NOVIEMBRE = new RangoFechas(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));

    private static InformesService informes;

    @BeforeAll
    static void cargarDatos() {
        var origen = new DriverManagerDataSource(BD.getJdbcUrl(), BD.getUsername(), BD.getPassword());
        Flyway.configure().dataSource(origen).locations("classpath:db/migration").load().migrate();
        new JdbcTemplate(origen).execute("""
                SET timezone = 'Europe/Madrid';
                INSERT INTO usuario (id, nombre, apellidos, email) VALUES (1, 'Lucía', 'Martínez', 'lucia@example.com');
                INSERT INTO tipo_habitacion (id, nombre) VALUES (1, 'Doble'), (2, 'Suite');
                INSERT INTO espacio (id, tipo, activo) VALUES
                    (1, 'HABITACION', TRUE), (2, 'HABITACION', TRUE), (3, 'HABITACION', FALSE), (4, 'SALA', TRUE);
                INSERT INTO habitacion (espacio_id, numero, planta, tipo_id, plazas) VALUES
                    (1, 101, 1, 1, 2), (2, 201, 2, 2, 2), (3, 102, 1, 1, 2);
                INSERT INTO sala (espacio_id, nombre, aforo, descripcion) VALUES (4, 'Sala Atlántico', 100, 'Sala');

                INSERT INTO reserva (id, localizador, cliente_id, creada_por, espacio_id, origen, estado, inicio, fin,
                                     huespedes_o_asistentes, precio_espacio, total, retenida_hasta, creada_en,
                                     cancelada_en) VALUES
                    -- 3 noches; hecha y pagada el 1 de noviembre a las 00:30 (en UTC aun es octubre)
                    (1, 'R1', 1, 1, 1, 'WEB', 'CONFIRMADA', '2026-11-10 15:00', '2026-11-13 12:00', 2, 300, 300, NULL,
                        '2026-11-01 00:30', NULL),
                    -- empieza en octubre: solo la noche del 1 cae en noviembre. Sin cobrar
                    (2, 'R2', 1, 1, 2, 'RECEPCION', 'CONFIRMADA', '2026-10-30 15:00', '2026-11-02 12:00', 2, 200, 200,
                        NULL, '2026-10-15 10:00', NULL),
                    -- cobrada en octubre y devuelta al cancelarla en noviembre
                    (3, 'R3', 1, 1, 1, 'WEB', 'CANCELADA', '2026-11-20 15:00', '2026-11-22 12:00', 2, 150, 150, NULL,
                        '2026-10-20 10:00', '2026-11-05 10:00'),
                    -- a medio pagar: no ocupa
                    (4, 'R4', 1, 1, 2, 'WEB', 'PENDIENTE_PAGO', '2026-11-28 15:00', '2026-12-02 12:00', 2, 400, 400,
                        '2026-11-19 10:10', '2026-11-19 10:00', NULL),
                    -- pago con tarjeta caducado
                    (5, 'R5', 1, 1, 2, 'WEB', 'CANCELADA', '2026-11-15 15:00', '2026-11-16 12:00', 2, 100, 100, NULL,
                        '2026-11-03 10:00', '2026-11-03 10:10'),
                    -- en una habitacion que despues se desactivo
                    (6, 'R6', 1, 1, 3, 'RECEPCION', 'CONFIRMADA', '2026-11-03 15:00', '2026-11-04 12:00', 2, 80, 80,
                        NULL, '2026-10-01 10:00', NULL),
                    -- sala: 4 horas
                    (7, 'R7', 1, 1, 4, 'RECEPCION', 'CONFIRMADA', '2026-11-12 09:00', '2026-11-12 13:00', 50, 240, 240,
                        NULL, '2026-11-02 10:00', NULL),
                    -- sala: dia completo (8 horas), pagada en octubre
                    (8, 'R8', 1, 1, 4, 'WEB', 'CONFIRMADA', '2026-11-14 00:00', '2026-11-15 00:00', 50, 320, 320, NULL,
                        '2026-10-10 10:00', NULL),
                    -- año anterior
                    (9, 'R9', 1, 1, 4, 'WEB', 'CONFIRMADA', '2025-11-14 09:00', '2025-11-14 11:00', 50, 100, 100, NULL,
                        '2025-11-10 10:00', NULL);
                INSERT INTO pago (reserva_id, metodo, estado, importe, fecha) VALUES
                    (1, 'TARJETA_TPVV', 'PAGADO', 300, '2026-11-01 00:30'),
                    (2, 'EN_HOTEL', 'PENDIENTE', 200, '2026-11-02 10:00'),
                    (3, 'TARJETA_TPVV', 'REEMBOLSADO', 150, '2026-10-20 10:00'),
                    (4, 'TARJETA_TPVV', 'RECHAZADO', 400, '2026-11-19 10:00'),
                    (5, 'TARJETA_TPVV', 'CANCELADO', 100, '2026-11-03 10:00'),
                    (7, 'EN_HOTEL', 'PAGADO', 240, '2026-11-12 09:00'),
                    (8, 'TARJETA_TPVV', 'PAGADO', 320, '2026-10-10 10:00'),
                    (9, 'TARJETA_TPVV', 'PAGADO', 100, '2025-11-10 10:00');
                -- por cambios de fechas (#77): 20 de R3 en octubre (al cancelar en noviembre se devuelven los otros
                -- 130), 40 de la sala R7 en noviembre y 10 de R8, cobrada en octubre
                INSERT INTO devolucion (pago_id, importe, fecha)
                    SELECT p.id, d.importe, d.fecha
                      FROM (VALUES (3, 20, TIMESTAMPTZ '2026-10-25 10:00'), (7, 40, TIMESTAMPTZ '2026-11-13 10:00'),
                                   (8, 10, TIMESTAMPTZ '2026-11-02 10:00')) d (reserva_id, importe, fecha)
                      JOIN pago p ON p.reserva_id = d.reserva_id;

                INSERT INTO bloqueo (espacio_id, desde, hasta, motivo, creado_por, liberado_en) VALUES
                    -- pisa las noches del 4 (hasta el 5 a las 12:00), 5 y 6
                    (2, '2026-11-05 00:00', '2026-11-07 00:00', 'Pintura', 1, NULL),
                    -- liberado antes de tiempo: pisa solo las noches del 19 y el 20
                    (2, '2026-11-20 00:00', '2026-11-30 00:00', 'Obras', 1, '2026-11-21 10:00'),
                    -- liberado antes de empezar: no cuenta
                    (1, '2026-11-25 00:00', '2026-11-27 00:00', 'Obras', 1, '2026-11-20 10:00'),
                    -- 4 horas de la sala
                    (4, '2026-11-20 10:00', '2026-11-20 14:00', 'Limpieza', 1, NULL);
                """);
        informes = new InformesService(new InformesRepository(new NamedParameterJdbcTemplate(origen)), RELOJ);
    }

    @Test
    void reservasHechasEnElRangoPorEstadoOrigenTipoYDia() {
        InformeReservas r = informes.reservas(NOVIEMBRE, Agrupacion.DIA);

        assertThat(r.total()).isEqualTo(4); // R1, R4, R5 y R7
        assertThat(r.porEstado()).extracting(DesgloseReservas::nombre, DesgloseReservas::total)
                .containsExactly(tupla("PENDIENTE_PAGO", 1L), tupla("CONFIRMADA", 2L), tupla("CANCELADA", 1L));
        assertThat(r.porOrigen()).extracting(DesgloseReservas::nombre, d -> d.porcentaje().toString())
                .containsExactly(tupla("WEB", "75.0"), tupla("RECEPCION", "25.0"));
        assertThat(r.porTipoEspacio()).extracting(DesgloseReservas::total).containsExactly(3L, 1L);
        assertThat(r.porPeriodo()).hasSize(30);
        assertThat(r.porPeriodo().getFirst().total()).as("hecha a las 00:30 del 1 en Madrid").isEqualTo(1);
        assertThat(r.porPeriodo().get(2).canceladas()).isEqualTo(1);
    }

    @Test
    void laOcupacionDescuentaLasHabitacionesBloqueadas() {
        InformeOcupacion o = informes.ocupacion(NOVIEMBRE, Agrupacion.MES);

        // 2 habitaciones activas x 30 noches + la noche de la desactivada; 5 bloqueadas; R1 (3), R2 (1) y R6 (1)
        assertThat(o.total()).isEqualTo(linea("Total", 61, 5, 56, 5, "8.9"));
        assertThat(o.porPeriodo()).containsExactly(linea("2026-11", 61, 5, 56, 5, "8.9"));
        assertThat(o.porTipo()).containsExactly(linea("Doble", 31, 0, 31, 4, "12.9"), linea("Suite", 30, 5, 25, 1, "4.0"));
        assertThat(o.porPlanta()).extracting(LineaOcupacion::nombre).containsExactly("Planta 1", "Planta 2");
        assertThat(o.diaMaximo()).isEqualTo(linea("2026-11-01", 2, 0, 2, 1, "50.0"));
        assertThat(o.explicacion()).contains("descontando las bloqueadas");

        assertThat(informes.ocupacion(NOVIEMBRE, Agrupacion.DIA).porPeriodo())
                .filteredOn(l -> l.nochesBloqueadas() > 0).extracting(LineaOcupacion::nombre)
                .containsExactly("2026-11-04", "2026-11-05", "2026-11-06", "2026-11-19", "2026-11-20");
    }

    @Test
    void losIngresosSonLoCobradoMenosLoDevuelto() {
        InformeIngresos i = informes.ingresos(new RangoFechas(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 11, 30)));

        assertThat(i.porMes()).containsExactly(
                new IngresosMes("2026-10", dec("470.00"), dec("20.00"), dec("450.00"), dec("0.00"), dec("450.00"),
                        dec("0.00")),
                new IngresosMes("2026-11", dec("540.00"), dec("180.00"), dec("360.00"), dec("200.00"), dec("160.00"),
                        dec("100.00")));
        assertThat(i.porMetodo()).containsExactlyInAnyOrder(
                new IngresosMetodo(MetodoPago.EN_HOTEL, dec("240.00"), dec("40.00"), dec("200.00")),
                new IngresosMetodo(MetodoPago.TARJETA_TPVV, dec("770.00"), dec("160.00"), dec("610.00")));
        assertThat(i.neto()).isEqualTo(dec("810.00"));
        assertThat(i.netoAnioAnterior()).isEqualTo(dec("100.00"));
        assertThat(i.variacion()).isEqualTo(dec("710.0"));
    }

    @Test
    void usoDeSalasConHorasIngresosYBloqueos() {
        InformeSalas s = informes.salas(NOVIEMBRE, Agrupacion.DIA);

        // 4 h + dia completo (8 h), sobre 30 x 8 h - 4 h bloqueadas
        assertThat(s.porSala()).containsExactly(
                new LineaSala("Sala Atlántico", 2, dec("12.0"), dec("236.0"), dec("5.1"), dec("510.00")));
        assertThat(s.porPeriodo()).hasSize(30).contains(
                new LineaSala("2026-11-12", 1, dec("4.0"), dec("8.0"), dec("50.0"), dec("200.00")),
                new LineaSala("2026-11-14", 1, dec("8.0"), dec("8.0"), dec("100.0"), dec("310.00")),
                new LineaSala("2026-11-20", 0, dec("0.0"), dec("4.0"), dec("0.0"), dec("0.00")));
    }

    @Test
    void elResumenCoincideConLosInformes() {
        assertThat(informes.resumen(NOVIEMBRE)).isEqualTo(new InformeResumen(NOVIEMBRE.desde(), NOVIEMBRE.hasta(),
                dec("360.00"), dec("8.9"), 5, 56, 4, 1, dec("5.1"), dec("12.0")));
    }

    @Test
    void lasExportacionesLlevanLosMismosDatosYNingunoPersonal() throws Exception {
        ExportadorInformes exportador = new ExportadorInformes(RELOJ);
        DocumentoInforme doc = DocumentoInforme.de(informes.salas(NOVIEMBRE, Agrupacion.MES));

        String csv = new String(exportador.csv(doc, NOVIEMBRE), StandardCharsets.UTF_8);
        assertThat(csv).startsWith("\uFEFFHotel Imperial;Informe de uso de salas\r\n")
                .contains("\r\nSala Atlántico;2;12,0;236,0;5,1;510,00\r\n")
                .doesNotContain("Lucía", "Martínez", "example.com", "R7");

        try (PdfReader lector = new PdfReader(exportador.pdf(doc, NOVIEMBRE))) {
            assertThat(new PdfTextExtractor(lector).getTextFromPage(1))
                    .contains("Del 01/11/2026 al 30/11/2026", "Sala Atlántico", "510,00")
                    .doesNotContain("Lucía", "Martínez", "example.com");
        }
    }

    private static LineaOcupacion linea(String nombre, long totales, long bloqueadas, long disponibles, long ocupadas,
            String porcentaje) {
        return new LineaOcupacion(nombre, totales, bloqueadas, disponibles, ocupadas, dec(porcentaje));
    }

    private static BigDecimal dec(String valor) {
        return new BigDecimal(valor);
    }

    private static Tuple tupla(Object... valores) {
        return Tuple.tuple(valores);
    }
}
