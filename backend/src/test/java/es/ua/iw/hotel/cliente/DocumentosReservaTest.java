package es.ua.iw.hotel.cliente;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.Test;

import es.ua.iw.hotel.cliente.dto.PerfilDto;
import es.ua.iw.hotel.modelo.EstadoPago;
import es.ua.iw.hotel.modelo.EstadoReserva;
import es.ua.iw.hotel.modelo.MetodoPago;
import es.ua.iw.hotel.modelo.OrigenReserva;
import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.modelo.TipoEspacio;
import es.ua.iw.hotel.modelo.UnidadSuplemento;
import es.ua.iw.hotel.reservas.dto.ReservaDto;

/** Justificante PDF y evento .ics de una reserva (RF-35). */
class DocumentosReservaTest {

    static final ReservaDto RESERVA = new ReservaDto("IMP-2612-7KQ4ZP", EstadoReserva.CONFIRMADA, OrigenReserva.WEB,
            new ReservaDto.EspacioReservado(TipoEspacio.HABITACION, 11L, "Habitación 102", 2L, "Doble superior"),
            OffsetDateTime.parse("2027-06-29T15:00:00+02:00"), OffsetDateTime.parse("2027-07-02T12:00:00+02:00"), 3, null,
            null, 2, new BigDecimal("315.00"),
            List.of(new ReservaDto.LineaSuplemento(2L, "Alojamiento y desayuno", UnidadSuplemento.NOCHE, 3,
                    new BigDecimal("24.00"), new BigDecimal("72.00"))),
            new BigDecimal("387.00"),
            new ReservaDto.PagoReserva(MetodoPago.EN_HOTEL, EstadoPago.PENDIENTE, new BigDecimal("387.00"),
                    new BigDecimal("0.00"), new BigDecimal("387.00"), new BigDecimal("0.00"),
                    new BigDecimal("0.00"), null),
            OffsetDateTime.parse("2027-06-27T15:00:00+02:00"), true, OffsetDateTime.parse("2026-12-08T11:00:00+01:00"),
            null, null, null);

    static final PerfilDto LUCIA = new PerfilDto(4L, "Lucía", "Martínez Soler", "lucia.martinez@example.com", null,
            null, null, null, null, null, false, Rol.CLIENTE, Instant.parse("2026-01-01T00:00:00Z"));

    private final DocumentosReserva documentos = new DocumentosReserva(
            Clock.fixed(Instant.parse("2026-12-08T10:00:00Z"), ZoneId.of("Europe/Madrid")));

    @Test
    void elJustificanteEsUnPdf() {
        byte[] pdf = documentos.justificante(RESERVA, LUCIA);

        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        assertThat(pdf.length).isGreaterThan(1000);
    }

    @Test
    void elJustificanteDiceLoPagadoLoPendienteYLoDevuelto() {
        assertThat(DocumentosReserva.textoPago(pago(EstadoPago.PENDIENTE, "30.00", "387.00", "30.00", "0.00")))
                .isEqualTo("Pago en el hotel: pendiente (30,00 €). Ya pagado: 387,00 €.");
        assertThat(DocumentosReserva.textoPago(pago(EstadoPago.PAGADO, "387.00", "258.00", "0.00", "129.00")))
                .isEqualTo("Pago en el hotel: pagado (258,00 €). Devuelto: 129,00 €.");
        assertThat(DocumentosReserva.textoPago(pago(EstadoPago.REEMBOLSADO, "387.00", "0.00", "0.00", "387.00")))
                .isEqualTo("Pago en el hotel: reembolsado (387,00 €).");
    }

    private static ReservaDto.PagoReserva pago(EstadoPago estado, String importe, String pagado, String pendiente,
            String devuelto) {
        return new ReservaDto.PagoReserva(MetodoPago.EN_HOTEL, estado, new BigDecimal(importe), new BigDecimal(pagado),
                new BigDecimal(pendiente), new BigDecimal(devuelto), new BigDecimal("0.00"), null);
    }

    @Test
    void elEventoDeCalendarioVaEnUtcConElLocalizador() {
        String ics = new String(documentos.calendario(RESERVA), StandardCharsets.UTF_8);

        assertThat(ics).startsWith("BEGIN:VCALENDAR\r\n").contains("END:VCALENDAR\r\n");
        assertThat(ics).contains("UID:IMP-2612-7KQ4ZP@hotelimperial.example");
        assertThat(ics).contains("DTSTART:20270629T130000Z", "DTEND:20270702T100000Z", "DTSTAMP:20261208T100000Z");
        // Las lineas largas se parten (RFC 5545): ninguna pasa de 75 octetos
        for (String linea : ics.split("\r\n")) {
            assertThat(linea.getBytes(StandardCharsets.UTF_8).length).isLessThanOrEqualTo(75);
        }
        assertThat(ics.replace("\r\n ", "")).contains("IMP-2612-7KQ4ZP. Total 387\\,00 €");
    }

    @Test
    void escapaLosCaracteresEspecialesDeICalendar() {
        assertThat(DocumentosReserva.escapar("a, b; c\\d")).isEqualTo("a\\, b\\; c\\\\d");
    }
}
