package es.ua.iw.hotel.seguridad;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import es.ua.iw.hotel.correo.ServicioCorreo;
import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.TipoToken;
import es.ua.iw.hotel.modelo.Usuario;
import es.ua.iw.hotel.repositorio.UsuarioRepository;

/** Recuperacion de contrasena: envia enlace solo a cuentas activas y nunca revela si el correo existe. */
class RecuperacionServiceTest {

    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final EnlacesAcceso enlaces = mock(EnlacesAcceso.class);
    private final ServicioCorreo correo = mock(ServicioCorreo.class);
    private final RecuperacionService servicio = new RecuperacionService(usuarios, enlaces, correo);

    @Test
    void enviaEnlaceDeRecuperacionSiLaCuentaEstaActiva() {
        Usuario activo = EnlacesAccesoTest.usuario(EstadoUsuario.ACTIVO);
        when(usuarios.findByEmailIgnoreCase("lucia@example.com")).thenReturn(Optional.of(activo));
        when(enlaces.crear(4L, TipoToken.RECUPERACION)).thenReturn("token-rec");

        servicio.solicitar("  lucia@example.com ");

        verify(enlaces).crear(4L, TipoToken.RECUPERACION);
        verify(correo).enviarRecuperacion("lucia@example.com", "Lucía", "token-rec");
    }

    @Test
    void noEnviaNadaSiElCorreoNoExisteOLaCuentaNoEstaActiva() {
        when(usuarios.findByEmailIgnoreCase("noexiste@example.com")).thenReturn(Optional.empty());
        when(usuarios.findByEmailIgnoreCase("pendiente@example.com"))
                .thenReturn(Optional.of(EnlacesAccesoTest.usuario(5L, EstadoUsuario.PENDIENTE_ACTIVACION)));
        when(usuarios.findByEmailIgnoreCase("desactivada@example.com"))
                .thenReturn(Optional.of(EnlacesAccesoTest.usuario(6L, EstadoUsuario.DESACTIVADO)));

        servicio.solicitar("noexiste@example.com");
        servicio.solicitar("pendiente@example.com");
        servicio.solicitar("desactivada@example.com");

        verifyNoInteractions(enlaces, correo);
    }
}
