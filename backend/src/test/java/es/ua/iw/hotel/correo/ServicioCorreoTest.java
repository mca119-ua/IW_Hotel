package es.ua.iw.hotel.correo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;

/** Enlaces, plantillas y comportamiento con y sin servidor SMTP. */
class ServicioCorreoTest {

    static final String WEB = "http://localhost:4200";

    /** Remitente falso que conserva los mensajes en vez de enviarlos. */
    static final class CorreoFalso extends JavaMailSenderImpl {
        final List<MimeMessage> enviados = new ArrayList<>();

        CorreoFalso() {
            setHost("localhost");
        }

        @Override
        public MimeMessage createMimeMessage() {
            return new MimeMessage(Session.getInstance(new Properties()));
        }

        @Override
        public void send(MimeMessage mimeMessage) {
            enviados.add(mimeMessage);
        }
    }

    @SuppressWarnings("unchecked")
    static ObjectProvider<JavaMailSender> proveedor(JavaMailSender remitente) {
        ObjectProvider<JavaMailSender> proveedor = mock(ObjectProvider.class);
        when(proveedor.getIfAvailable()).thenReturn(remitente);
        return proveedor;
    }

    @Test
    void elEnlaceDeActivacionApuntaALaWebYAlToken() {
        ServicioCorreo correo = new ServicioCorreo(proveedor(new CorreoFalso()), "localhost", "no-reply@x", WEB);

        assertThat(correo.enlaceActivacion("abc123")).isEqualTo(WEB + "/activar?token=abc123");
    }

    @Test
    void elEnlaceDeRecuperacionApuntaALaWebYAlToken() {
        ServicioCorreo correo = new ServicioCorreo(proveedor(new CorreoFalso()), "localhost", "no-reply@x", WEB);

        assertThat(correo.enlaceRecuperacion("xyz")).isEqualTo(WEB + "/nueva-contrasena?token=xyz");
    }

    @Test
    void seQuitaLaBarraFinalDeLaUrlDeLaWeb() {
        ServicioCorreo correo = new ServicioCorreo(proveedor(new CorreoFalso()), "localhost", "no-reply@x",
                WEB + "/");

        assertThat(correo.enlaceActivacion("t")).isEqualTo(WEB + "/activar?token=t");
    }

    @Test
    void conSmtpConfiguradoSeEnviaElCorreo() throws Exception {
        CorreoFalso falso = new CorreoFalso();
        ServicioCorreo correo = new ServicioCorreo(proveedor(falso), "localhost",
                "no-reply@hotelimperial.example", WEB);

        assertThat(correo.enviarActivacion("lucia@example.com", "Lucía", "abc")).isTrue();

        assertThat(falso.enviados).hasSize(1);
        assertThat(falso.enviados.get(0).getSubject()).isEqualTo("Activa tu cuenta del Hotel Imperial");
    }

    @Test
    void sinSmtpConfiguradoSeEscribeEnElLogYNoSeEnvia() {
        CorreoFalso falso = new CorreoFalso();
        ServicioCorreo correo = new ServicioCorreo(proveedor(falso), "", "no-reply@x", WEB);

        assertThat(correo.enviarRecuperacion("lucia@example.com", null, "xyz")).isFalse();
        assertThat(falso.enviados).isEmpty();
    }

    @Test
    void siNoHayRemitenteDisponibleNoFalla() {
        @SuppressWarnings("unchecked")
        ObjectProvider<JavaMailSender> proveedor = mock(ObjectProvider.class);
        ServicioCorreo correo = new ServicioCorreo(proveedor, "localhost", "no-reply@x", WEB);

        assertThat(correo.enviarActivacion("x@y.example", "X", "t")).isFalse();
    }
}
