package es.ua.iw.hotel.contacto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;

import es.ua.iw.hotel.contacto.dto.MensajeContactoPeticion;
import es.ua.iw.hotel.modelo.MensajeContacto;
import es.ua.iw.hotel.repositorio.MensajeContactoRepository;

/** El mensaje se guarda sin espacios sobrantes y con la fecha del reloj. */
class MensajeContactoServiceTest {

    private final MensajeContactoRepository mensajes = mock(MensajeContactoRepository.class);
    private final Clock reloj = Clock.fixed(Instant.parse("2026-12-08T10:00:00Z"), ZoneId.of("Europe/Madrid"));
    private final MensajeContactoService servicio = new MensajeContactoService(mensajes, reloj);

    @Test
    void guardaElMensajeConLaFechaDelReloj() {
        when(mensajes.save(any(MensajeContacto.class))).thenAnswer(inv -> inv.getArgument(0));

        var dto = servicio.crear(new MensajeContactoPeticion(" Ana Ruiz ", " ana.ruiz@example.com ",
                " ¿Hay aparcamiento? ", true));

        assertThat(dto.nombre()).isEqualTo("Ana Ruiz");
        assertThat(dto.email()).isEqualTo("ana.ruiz@example.com");
        assertThat(dto.mensaje()).isEqualTo("¿Hay aparcamiento?");
        assertThat(dto.enviadoEn()).isEqualTo(reloj.instant());
        verify(mensajes).save(any(MensajeContacto.class));
    }
}
