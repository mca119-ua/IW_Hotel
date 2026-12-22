package es.ua.iw.hotel.seguridad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import es.ua.iw.hotel.correo.ServicioCorreo;
import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.modelo.TipoToken;
import es.ua.iw.hotel.modelo.Usuario;
import es.ua.iw.hotel.repositorio.UsuarioRepository;
import es.ua.iw.hotel.seguridad.dto.RegistroPeticion;

/** Registro de clientes y reenvio de activacion: crea cuenta pendiente, envia enlace y no revela correos duplicados. */
class RegistroServiceTest {

    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final EnlacesAcceso enlaces = mock(EnlacesAcceso.class);
    private final ServicioCorreo correo = mock(ServicioCorreo.class);
    private final EsperaActivacionService esperas = mock(EsperaActivacionService.class);
    private final RegistroService servicio = new RegistroService(usuarios, enlaces, correo, esperas);

    @Test
    void registraClientePendienteYEnviaEnlaceDeActivacion() {
        when(usuarios.findByEmailIgnoreCase("Carlos.Navarro@Example.com")).thenReturn(Optional.empty());
        when(usuarios.save(any(Usuario.class))).thenAnswer(inv -> {
            Usuario u = inv.getArgument(0);
            ReflectionTestUtils.setField(u, "id", 11L);
            return u;
        });
        when(enlaces.crear(11L, TipoToken.ACTIVACION)).thenReturn("token-activacion");

        when(esperas.crear(11L)).thenReturn("identificador");

        assertThat(servicio.registrar(peticion("  Carlos.Navarro@Example.com  "))).isEqualTo("identificador");

        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).save(guardado.capture());
        Usuario u = guardado.getValue();
        assertThat(u.getNombre()).isEqualTo("Carlos");
        assertThat(u.getApellidos()).isEqualTo("Navarro Gómez");
        assertThat(u.getEmail()).isEqualTo("carlos.navarro@example.com");
        assertThat(u.getRol()).isEqualTo(Rol.CLIENTE);
        assertThat(u.getEstado()).isEqualTo(EstadoUsuario.PENDIENTE_ACTIVACION);
        assertThat(u.isEmailConfirmado()).isFalse();
        assertThat(u.getPasswordHash()).isNull();
        assertThat(u.isAceptaBoletin()).isFalse();

        verify(enlaces).crear(11L, TipoToken.ACTIVACION);
        verify(correo).enviarActivacion("carlos.navarro@example.com", "Carlos", "token-activacion");
    }

    @Test
    void siElCorreoYaTieneCuentaActivaNoCreaNadaNiEnviaCorreo() {
        Usuario activo = EnlacesAccesoTest.usuario(EstadoUsuario.ACTIVO);
        when(usuarios.findByEmailIgnoreCase("lucia@example.com")).thenReturn(Optional.of(activo));

        when(esperas.crear(null)).thenReturn("identificador");

        // Devuelve un identificador igual que en un registro nuevo (RNF-07)
        assertThat(servicio.registrar(peticion("lucia@example.com"))).isEqualTo("identificador");

        verify(usuarios, never()).save(any());
        verifyNoInteractions(enlaces, correo);
    }

    @Test
    void siElCorreoPerteneceACuentaDesactivadaNoCreaNadaNiEnviaCorreo() {
        Usuario desactivado = EnlacesAccesoTest.usuario(EstadoUsuario.DESACTIVADO);
        when(usuarios.findByEmailIgnoreCase("lucia@example.com")).thenReturn(Optional.of(desactivado));

        when(esperas.crear(null)).thenReturn("identificador");

        // Devuelve un identificador igual que en un registro nuevo (RNF-07)
        assertThat(servicio.registrar(peticion("lucia@example.com"))).isEqualTo("identificador");

        verify(usuarios, never()).save(any());
        verifyNoInteractions(enlaces, correo);
    }

    @Test
    void siElCorreoEstaPendienteDeActivarNoDuplicaYReenviaEnlace() {
        Usuario pendiente = EnlacesAccesoTest.usuario(EstadoUsuario.PENDIENTE_ACTIVACION);
        when(usuarios.findByEmailIgnoreCase("lucia@example.com")).thenReturn(Optional.of(pendiente));
        when(enlaces.crear(4L, TipoToken.ACTIVACION)).thenReturn("nuevo-token");

        when(esperas.crear(4L)).thenReturn("identificador");

        assertThat(servicio.registrar(peticion("lucia@example.com"))).isEqualTo("identificador");

        verify(usuarios, never()).save(any());
        verify(enlaces).crear(4L, TipoToken.ACTIVACION);
        verify(correo).enviarActivacion("lucia@example.com", "Lucía", "nuevo-token");
    }

    @Test
    void reenviarActivacionSoloEnviaSiLaCuentaEstaPendiente() {
        Usuario pendiente = EnlacesAccesoTest.usuario(EstadoUsuario.PENDIENTE_ACTIVACION);
        when(usuarios.findByEmailIgnoreCase("lucia@example.com")).thenReturn(Optional.of(pendiente));
        when(enlaces.crear(4L, TipoToken.ACTIVACION)).thenReturn("reenvio-token");

        servicio.reenviarActivacion("  lucia@example.com ");

        verify(enlaces).crear(4L, TipoToken.ACTIVACION);
        verify(correo).enviarActivacion("lucia@example.com", "Lucía", "reenvio-token");
    }

    @Test
    void reenviarActivacionIgnoraCuentasActivasOInexistentes() {
        when(usuarios.findByEmailIgnoreCase("activa@example.com"))
                .thenReturn(Optional.of(EnlacesAccesoTest.usuario(EstadoUsuario.ACTIVO)));
        when(usuarios.findByEmailIgnoreCase("noexiste@example.com")).thenReturn(Optional.empty());

        servicio.reenviarActivacion("activa@example.com");
        servicio.reenviarActivacion("noexiste@example.com");

        verifyNoInteractions(enlaces, correo);
    }

    private static RegistroPeticion peticion(String email) {
        return new RegistroPeticion(" Carlos ", " Navarro Gómez ", LocalDate.of(1995, 4, 12), "Española",
                email, "+34 612 345 678", "España", "03001", "Alicante", true, null);
    }
}
