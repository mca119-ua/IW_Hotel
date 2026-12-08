package es.ua.iw.hotel.correo;

import java.nio.charset.StandardCharsets;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

/**
 * Envio de los correos de la cuenta: activacion y recuperacion de la contrasena.
 *
 * <p>En local los correos se entregan a Mailpit (ver {@code docker-compose.yml}): SMTP en el
 * puerto 1025 y bandeja web en <a href="http://localhost:8025">http://localhost:8025</a>. Si no
 * hay servidor SMTP configurado (por ejemplo, la API desplegada), el correo se escribe en el log
 * en lugar de enviarse, para que el registro y la recuperacion sigan funcionando.</p>
 */
@Service
public class ServicioCorreo {

    private static final Logger LOG = LoggerFactory.getLogger(ServicioCorreo.class);

    /** Correo ya construido, antes de decidir si se envia por SMTP o se escribe en el log. */
    public record Correo(String destinatario, String asunto, String texto, String html, String enlace) {
    }

    private final ObjectProvider<JavaMailSender> remitentes;
    private final String servidor;
    private final String remitente;
    private final String urlWeb;

    public ServicioCorreo(ObjectProvider<JavaMailSender> remitentes,
            @Value("${spring.mail.host:}") String servidor,
            @Value("${hotel.correo.remitente:no-reply@hotelimperial.example}") String remitente,
            @Value("${hotel.web.url:http://localhost:4200}") String urlWeb) {
        this.remitentes = remitentes;
        this.servidor = servidor == null ? "" : servidor.strip();
        this.remitente = remitente;
        this.urlWeb = urlWeb.endsWith("/") ? urlWeb.substring(0, urlWeb.length() - 1) : urlWeb;
    }

    /** Enlace para elegir la contrasena la primera vez. */
    public String enlaceActivacion(String token) {
        return urlWeb + "/activar?token=" + token;
    }

    /** Enlace para elegir una contrasena nueva (recuperacion). */
    public String enlaceRecuperacion(String token) {
        return urlWeb + "/nueva-contrasena?token=" + token;
    }

    /** Correo con el enlace para activar la cuenta. */
    public boolean enviarActivacion(String destinatario, String nombre, String token) {
        String enlace = enlaceActivacion(token);
        String saludo = saludo(nombre);
        Correo correo = new Correo(destinatario, "Activa tu cuenta del Hotel Imperial",
                texto(saludo,
                        "Gracias por registrarte en el Hotel Imperial. Para activar tu cuenta y elegir "
                                + "tu contrasena, abre este enlace:",
                        enlace, "El enlace es de un solo uso y caduca en 24 horas."),
                html(saludo, "Tu cuenta ya casi esta lista",
                        "Gracias por registrarte en el <strong>Hotel Imperial</strong>. Pulsa el boton para "
                                + "activar tu cuenta y elegir tu contrasena.",
                        enlace, "Activar mi cuenta", "El enlace es de un solo uso y caduca en 24 horas."),
                enlace);
        return enviar(correo);
    }

    /** Correo con el enlace para elegir una contrasena nueva. */
    public boolean enviarRecuperacion(String destinatario, String nombre, String token) {
        String enlace = enlaceRecuperacion(token);
        String saludo = saludo(nombre);
        Correo correo = new Correo(destinatario, "Recupera el acceso al Hotel Imperial",
                texto(saludo,
                        "Hemos recibido una peticion para cambiar la contrasena de tu cuenta. Si has sido tu, "
                                + "abre este enlace:",
                        enlace, "El enlace caduca en 15 minutos. Si no has pedido el cambio, ignora este correo."),
                html(saludo, "Recupera tu acceso",
                        "Hemos recibido una petición para cambiar la contraseña de tu cuenta. Si has sido tú, "
                                + "pulsa el botón.",
                        enlace, "Elegir nueva contraseña",
                        "El enlace caduca en 15 minutos. Si no has pedido el cambio, ignora este correo."),
                enlace);
        return enviar(correo);
    }

    /** Envia el correo por SMTP o, si no hay servidor configurado, lo escribe en el log. */
    public boolean enviar(Correo correo) {
        JavaMailSender remitente = servidor.isEmpty() ? null : remitentes.getIfAvailable();
        if (remitente == null) {
            LOG.info("Correo (sin SMTP configurado) para {}: {} -> {}", correo.destinatario(), correo.asunto(),
                    correo.enlace());
            LOG.debug("Texto del correo para {}:\n{}", correo.destinatario(), correo.texto());
            return false;
        }
        try {
            MimeMessage mensaje = remitente.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mensaje, true, StandardCharsets.UTF_8.name());
            helper.setFrom(this.remitente);
            helper.setTo(correo.destinatario());
            helper.setSubject(correo.asunto());
            helper.setText(correo.texto(), correo.html());
            remitente.send(mensaje);
            LOG.info("Correo enviado a {}: {}", correo.destinatario(), correo.asunto());
            return true;
        } catch (MessagingException | RuntimeException e) {
            // Un fallo de correo no debe romper el registro o la recuperacion: se deja constancia y se sigue.
            LOG.error("No se ha podido enviar el correo a {}: {}", correo.destinatario(), e.getMessage());
            return false;
        }
    }

    private static String saludo(String nombre) {
        return nombre == null || nombre.isBlank() ? "Hola:" : "Hola, " + nombre.strip() + ":";
    }

    private static String texto(String saludo, String introduccion, String enlace, String aviso) {
        return saludo + "\n\n" + introduccion + "\n\n" + enlace + "\n\n" + aviso + "\n\nHotel Imperial";
    }

    private static String html(String saludo, String titulo, String introduccion, String enlace, String boton,
            String aviso) {
        String enlaceSeguro = HtmlUtils.htmlEscape(enlace);
        return """
                <!doctype html>
                <html lang="es">
                <body style="margin:0;padding:0;background:#f4f1ea;font-family:Arial,Helvetica,sans-serif;color:#2b2b2b">
                  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="padding:24px">
                    <tr><td align="center">
                      <table role="presentation" width="100%%" style="max-width:560px;background:#ffffff;border-radius:12px;overflow:hidden">
                        <tr><td style="padding:24px 28px;background:#7a1f2b;color:#ffffff">
                          <h1 style="margin:0;font-size:20px">Hotel Imperial</h1>
                        </td></tr>
                        <tr><td style="padding:28px">
                          <p style="margin:0 0 16px">%s</p>
                          <h2 style="margin:0 0 16px;font-size:18px">%s</h2>
                          <p style="margin:0 0 24px">%s</p>
                          <p style="margin:0 0 24px">
                            <a href="%s" style="display:inline-block;padding:12px 22px;background:#7a1f2b;color:#ffffff;border-radius:8px;text-decoration:none;font-weight:bold">%s</a>
                          </p>
                          <p style="margin:0 0 8px;font-size:12px;color:#666">Si el botón no funciona, copia este enlace:</p>
                          <p style="margin:0 0 24px;font-size:12px;word-break:break-all"><a href="%s" style="color:#7a1f2b">%s</a></p>
                          <p style="margin:0;font-size:13px;color:#666">%s</p>
                        </td></tr>
                        <tr><td style="padding:16px 28px;background:#f4f1ea;font-size:12px;color:#666">
                          Hotel Imperial · Este mensaje se ha enviado automáticamente, no lo respondas.
                        </td></tr>
                      </table>
                    </td></tr>
                  </table>
                </body>
                </html>
                """.formatted(HtmlUtils.htmlEscape(saludo), HtmlUtils.htmlEscape(titulo),
                HtmlUtils.htmlEscape(introduccion), enlaceSeguro, HtmlUtils.htmlEscape(boton), enlaceSeguro,
                enlaceSeguro, HtmlUtils.htmlEscape(aviso));
    }
}
