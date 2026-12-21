package es.ua.iw.hotel.informes;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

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

import es.ua.iw.hotel.disponibilidad.PeriodoReserva;
import es.ua.iw.hotel.informes.DocumentoInforme.Tabla;

/** Escribe un informe en CSV o en PDF (RF-38, HU-25). */
@Component
public class ExportadorInformes {

    private static final String HOTEL = "Hotel Imperial";
    private static final Locale ES = Locale.forLanguageTag("es-ES");
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DIA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final Color GRANATE = new Color(0x7a, 0x1f, 0x2b);
    private static final Color GRIS = new Color(0x66, 0x66, 0x66);
    private static final Color GRIS_CLARO = new Color(0xdd, 0xdd, 0xdd);

    private final Clock reloj;

    public ExportadorInformes(Clock reloj) {
        this.reloj = reloj;
    }

    // ───────────── CSV ─────────────

    /**
     * CSV en UTF-8 para abrirlo en una hoja de calculo en español: con BOM (si no, Excel estropea los acentos),
     * separado por punto y coma y con coma decimal. Cada tabla lleva su titulo y una linea en blanco delante.
     */
    byte[] csv(DocumentoInforme doc, RangoFechas rango) {
        StringBuilder sb = new StringBuilder("\uFEFF");
        linea(sb, List.of(HOTEL, doc.titulo()));
        linea(sb, List.of("Desde", rango.desde(), "Hasta", rango.hasta()));
        linea(sb, List.of(doc.explicacion()));
        for (Tabla t : doc.tablas()) {
            linea(sb, List.of());
            linea(sb, List.of(t.titulo()));
            linea(sb, t.cabecera());
            t.filas().forEach(f -> linea(sb, f));
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static void linea(StringBuilder sb, List<?> celdas) {
        sb.append(celdas.stream().map(ExportadorInformes::celdaCsv).collect(Collectors.joining(";"))).append("\r\n");
    }

    static String celdaCsv(Object valor) {
        if (valor instanceof BigDecimal n) {
            return n.toPlainString().replace('.', ',');
        }
        String texto = valor.toString();
        // Un nombre que empiece asi se ejecutaria como formula al abrir el fichero en una hoja de calculo
        if (valor instanceof String && !texto.isEmpty() && "=+-@\t\r".indexOf(texto.charAt(0)) >= 0) {
            texto = "'" + texto;
        }
        boolean entreComillas = texto.chars().anyMatch(c -> ";\"\r\n".indexOf(c) >= 0);
        return entreComillas ? "\"" + texto.replace("\"", "\"\"") + "\"" : texto;
    }

    // ───────────── PDF ─────────────

    byte[] pdf(DocumentoInforme doc, RangoFechas rango) {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        Document pdf = new Document(PageSize.A4, 40, 40, 40, 40);
        PdfWriter.getInstance(pdf, salida);
        pdf.addTitle(doc.titulo() + " · " + HOTEL);
        pdf.addAuthor(HOTEL);
        pdf.open();

        Font pequena = new Font(Font.HELVETICA, 8, Font.NORMAL, GRIS);
        Font subtitulo = new Font(Font.HELVETICA, 12, Font.BOLD);
        pdf.add(new Paragraph(HOTEL, new Font(Font.HELVETICA, 20, Font.BOLD, GRANATE)));
        pdf.add(new Paragraph(doc.titulo(), new Font(Font.HELVETICA, 14, Font.BOLD)));
        pdf.add(new Paragraph("Del " + DIA.format(rango.desde()) + " al " + DIA.format(rango.hasta()),
                new Font(Font.HELVETICA, 10)));
        Paragraph explicacion = new Paragraph(doc.explicacion(), pequena);
        explicacion.setLeading(11);
        explicacion.setSpacingBefore(6);
        pdf.add(explicacion);

        for (Tabla t : doc.tablas()) {
            Paragraph titulo = new Paragraph(t.titulo(), subtitulo);
            titulo.setSpacingBefore(14);
            titulo.setSpacingAfter(6);
            pdf.add(titulo);
            pdf.add(tablaPdf(t));
        }

        Paragraph pie = new Paragraph("Generado el " + DIA_HORA.format(LocalDateTime.now(
                reloj.withZone(PeriodoReserva.ZONA_HOTEL))) + ". Datos agregados, sin datos personales.", pequena);
        pie.setSpacingBefore(18);
        pdf.add(pie);
        pdf.close();
        return salida.toByteArray();
    }

    private static PdfPTable tablaPdf(Tabla t) {
        float[] anchos = new float[t.cabecera().size()];
        for (int i = 0; i < anchos.length; i++) {
            anchos[i] = i == 0 ? 1.8f : 1f; // la primera columna suele ser un nombre
        }
        PdfPTable tabla = new PdfPTable(anchos);
        tabla.setWidthPercentage(100);
        tabla.setHeaderRows(1); // la cabecera se repite en cada pagina
        Font cabecera = new Font(Font.HELVETICA, 8, Font.BOLD, GRIS);
        Font normal = new Font(Font.HELVETICA, 9);
        for (int i = 0; i < t.cabecera().size(); i++) {
            // Cada titulo de columna se alinea como sus valores
            boolean numerica = !t.filas().isEmpty() && t.filas().getFirst().get(i) instanceof Number;
            tabla.addCell(celdaPdf(t.cabecera().get(i), cabecera, numerica));
        }
        for (List<Object> fila : t.filas()) {
            for (Object valor : fila) {
                tabla.addCell(celdaPdf(textoPdf(valor), normal, valor instanceof Number));
            }
        }
        return tabla;
    }

    private static PdfPCell celdaPdf(String texto, Font fuente, boolean numerica) {
        PdfPCell c = new PdfPCell(new Phrase(texto, fuente));
        c.setBorder(Rectangle.BOTTOM);
        c.setBorderColor(GRIS_CLARO);
        c.setPaddingTop(3);
        c.setPaddingBottom(4);
        c.setHorizontalAlignment(numerica ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
        return c;
    }

    private static String textoPdf(Object valor) {
        return switch (valor) {
            case BigDecimal n -> String.format(ES, "%,." + n.scale() + "f", n);
            case Long n -> String.format(ES, "%,d", n);
            default -> valor.toString();
        };
    }
}
