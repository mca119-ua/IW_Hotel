package es.ua.iw.hotel.cliente;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

import es.ua.iw.hotel.cliente.dto.PerfilDto;
import es.ua.iw.hotel.disponibilidad.PeriodoReserva;
import es.ua.iw.hotel.modelo.EstadoPago;
import es.ua.iw.hotel.modelo.EstadoReserva;
import es.ua.iw.hotel.reservas.dto.ReservaDto;

/** Justificante en PDF y evento de calendario (.ics) de una reserva (RF-35). */
@Component
public class DocumentosReserva {

    static final String HOTEL = "Hotel Imperial";
    static final String DIRECCION = "Calle Mayor, 25 · 03600 Elda (Alicante)";

    private static final Locale ES = Locale.forLanguageTag("es-ES");
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DIA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter ICS = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");
    private static final Color GRANATE = new Color(0x7a, 0x1f, 0x2b);
    private static final Color GRIS = new Color(0x66, 0x66, 0x66);

    private final Clock reloj;

    public DocumentosReserva(Clock reloj) {
        this.reloj = reloj;
    }

    // ───────────── Justificante ─────────────

    public byte[] justificante(ReservaDto r, PerfilDto cliente) {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 50, 50, 50, 50);
        PdfWriter.getInstance(doc, salida);
        doc.addTitle("Justificante de reserva " + r.localizador());
        doc.addAuthor(HOTEL);
        doc.open();

        Font titulo = new Font(Font.HELVETICA, 22, Font.BOLD, GRANATE);
        Font subtitulo = new Font(Font.HELVETICA, 13, Font.BOLD);
        Font normal = new Font(Font.HELVETICA, 10);
        Font pequena = new Font(Font.HELVETICA, 8, Font.NORMAL, GRIS);

        doc.add(new Paragraph(HOTEL, titulo));
        doc.add(new Paragraph(DIRECCION, pequena));
        Paragraph cabecera = new Paragraph("Justificante de reserva", subtitulo);
        cabecera.setSpacingBefore(18);
        cabecera.setSpacingAfter(8);
        doc.add(cabecera);

        PdfPTable datos = tabla(new float[] { 35, 65 });
        fila(datos, "Localizador", r.localizador(), true);
        fila(datos, "Estado", estado(r), true);
        fila(datos, "Cliente", cliente.nombre() + " " + cliente.apellidos(), false);
        fila(datos, "Correo", cliente.email(), false);
        String espacio = r.espacio().tipoHabitacion() == null ? r.espacio().nombre()
                : r.espacio().nombre() + " (" + r.espacio().tipoHabitacion() + ")";
        fila(datos, "Espacio", espacio, false);
        if (r.noches() != null) {
            fila(datos, "Entrada", DIA.format(r.inicio()) + " desde las " + HORA.format(r.inicio()), false);
            fila(datos, "Salida", DIA.format(r.fin()) + " hasta las " + HORA.format(r.fin()), false);
            fila(datos, "Noches", String.valueOf(r.noches()), false);
            fila(datos, "Huéspedes", String.valueOf(r.personas()), false);
        } else {
            fila(datos, "Fecha", DIA.format(r.inicio()), false);
            fila(datos, "Horario", Boolean.TRUE.equals(r.diaCompleto()) ? "Día completo"
                    : HORA.format(r.inicio()) + " a " + HORA.format(r.fin()), false);
            fila(datos, "Asistentes", String.valueOf(r.personas()), false);
        }
        doc.add(datos);

        Paragraph precio = new Paragraph("Desglose del precio (IVA incluido)", subtitulo);
        precio.setSpacingBefore(16);
        precio.setSpacingAfter(8);
        doc.add(precio);
        PdfPTable desglose = tabla(new float[] { 70, 30 });
        importe(desglose, "Espacio", r.precioEspacio(), false);
        for (ReservaDto.LineaSuplemento s : r.suplementos()) {
            importe(desglose, s.nombre() + " (" + s.cantidad() + " × " + euros(s.precioUnitario()) + ")", s.importe(),
                    false);
        }
        importe(desglose, "Total", r.total(), true);
        doc.add(desglose);

        Paragraph pago = new Paragraph(textoPago(r.pago()), normal);
        pago.setSpacingBefore(12);
        doc.add(pago);
        if (r.estado() != EstadoReserva.CANCELADA) {
            doc.add(new Paragraph("Cancelación gratuita desde tu cuenta hasta el "
                    + DIA_HORA.format(r.cancelableHasta()) + "; después, llama a recepción.", normal));
        }
        Paragraph pie = new Paragraph("Emitido el " + DIA_HORA.format(ahora()) + ". " + HOTEL
                + " · Este documento no es una factura.", pequena);
        pie.setSpacingBefore(24);
        doc.add(pie);
        doc.close();
        return salida.toByteArray();
    }

    private static PdfPTable tabla(float[] anchos) {
        PdfPTable t = new PdfPTable(anchos);
        t.setWidthPercentage(100);
        return t;
    }

    private static void fila(PdfPTable t, String etiqueta, String valor, boolean destacado) {
        t.addCell(celda(etiqueta, new Font(Font.HELVETICA, 10, Font.NORMAL, GRIS), Element.ALIGN_LEFT));
        t.addCell(celda(valor == null ? "" : valor, new Font(Font.HELVETICA, 10, destacado ? Font.BOLD : Font.NORMAL),
                Element.ALIGN_LEFT));
    }

    private static void importe(PdfPTable t, String concepto, BigDecimal valor, boolean total) {
        Font f = new Font(Font.HELVETICA, total ? 12 : 10, total ? Font.BOLD : Font.NORMAL);
        PdfPCell c1 = celda(concepto, f, Element.ALIGN_LEFT);
        PdfPCell c2 = celda(euros(valor), f, Element.ALIGN_RIGHT);
        if (total) {
            c1.setBorder(Rectangle.TOP);
            c2.setBorder(Rectangle.TOP);
        }
        t.addCell(c1);
        t.addCell(c2);
    }

    private static PdfPCell celda(String texto, Font f, int alineacion) {
        PdfPCell c = new PdfPCell(new Phrase(texto, f));
        c.setBorder(Rectangle.NO_BORDER);
        c.setPaddingTop(4);
        c.setPaddingBottom(4);
        c.setHorizontalAlignment(alineacion);
        return c;
    }

    private static String estado(ReservaDto r) {
        return switch (r.estado()) {
            case CONFIRMADA -> "Confirmada";
            case PENDIENTE_PAGO -> "Pendiente de pago";
            case CANCELADA -> "Cancelada el " + DIA_HORA.format(r.canceladaEn());
        };
    }

    static String textoPago(ReservaDto.PagoReserva p) {
        if (p == null) {
            return "";
        }
        String metodo = switch (p.metodo()) {
            case EN_HOTEL -> "en el hotel";
            case TARJETA_TPVV -> "con tarjeta";
        };
        String estado = switch (p.estado()) {
            case PENDIENTE -> "pendiente";
            case PAGADO -> "pagado";
            case RECHAZADO -> "rechazado";
            case CANCELADO -> "anulado";
            case REEMBOLSADO -> "reembolsado";
        };
        BigDecimal importe = switch (p.estado()) {
            case PENDIENTE -> p.pendiente();
            case PAGADO -> p.pagado();
            case REEMBOLSADO -> p.devuelto();
            case RECHAZADO, CANCELADO -> p.importe();
        };
        String texto = "Pago " + metodo + ": " + estado + " (" + euros(importe) + ").";
        if (p.estado() != EstadoPago.PAGADO && p.pagado().signum() > 0) {
            texto += " Ya pagado: " + euros(p.pagado()) + ".";
        }
        if (p.estado() != EstadoPago.REEMBOLSADO && p.devuelto().signum() > 0) {
            texto += " Devuelto: " + euros(p.devuelto()) + ".";
        }
        return texto;
    }

    static String euros(BigDecimal valor) {
        return String.format(ES, "%,.2f €", valor);
    }

    // ───────────── Calendario ─────────────

    /** Evento iCalendar (RFC 5545) con la estancia o el uso de la sala, en UTC. */
    public byte[] calendario(ReservaDto r) {
        String espacio = r.espacio().tipoHabitacion() == null ? r.espacio().nombre()
                : r.espacio().nombre() + " (" + r.espacio().tipoHabitacion() + ")";
        String resumen = (r.noches() != null ? "Estancia en el " : "Sala en el ") + HOTEL + " · " + espacio;
        String descripcion = "Localizador " + r.localizador() + ". Total " + euros(r.total()) + " (IVA incluido). "
                + "Cancelación desde tu cuenta hasta el " + DIA_HORA.format(r.cancelableHasta()) + ".";
        String ics = String.join("\r\n",
                "BEGIN:VCALENDAR",
                "VERSION:2.0",
                "PRODID:-//Hotel Imperial//Reservas//ES",
                "CALSCALE:GREGORIAN",
                "METHOD:PUBLISH",
                "BEGIN:VEVENT",
                "UID:" + r.localizador() + "@hotelimperial.example",
                "DTSTAMP:" + utc(ahora()),
                "DTSTART:" + utc(r.inicio()),
                "DTEND:" + utc(r.fin()),
                plegar("SUMMARY:" + escapar(resumen)),
                plegar("LOCATION:" + escapar(HOTEL + ", " + DIRECCION)),
                plegar("DESCRIPTION:" + escapar(descripcion)),
                "STATUS:CONFIRMED",
                "END:VEVENT",
                "END:VCALENDAR", "");
        return ics.getBytes(StandardCharsets.UTF_8);
    }

    private static String utc(OffsetDateTime t) {
        return ICS.format(t.withOffsetSameInstant(ZoneOffset.UTC));
    }

    /** Texto de una propiedad iCalendar: se escapan la barra invertida, el punto y coma y la coma. */
    static String escapar(String texto) {
        return texto.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\n", "\\n");
    }

    /** Las lineas de mas de 75 octetos se parten y la continuacion empieza por un espacio (RFC 5545, 3.1). */
    static String plegar(String linea) {
        StringBuilder sb = new StringBuilder();
        int octetos = 0;
        for (int i = 0; i < linea.length(); ) {
            int cp = linea.codePointAt(i);
            int largo = new String(Character.toChars(cp)).getBytes(StandardCharsets.UTF_8).length;
            if (octetos + largo > 75) {
                sb.append("\r\n ");
                octetos = 1;
            }
            sb.appendCodePoint(cp);
            octetos += largo;
            i += Character.charCount(cp);
        }
        return sb.toString();
    }

    private OffsetDateTime ahora() {
        return Instant.now(reloj).atZone(PeriodoReserva.ZONA_HOTEL).toOffsetDateTime();
    }
}
