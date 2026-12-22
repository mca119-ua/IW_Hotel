package es.ua.iw.hotel.cliente;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import es.ua.iw.hotel.cliente.dto.PerfilDto;
import es.ua.iw.hotel.cliente.dto.PerfilPeticion;
import es.ua.iw.hotel.comun.ConflictoException;
import es.ua.iw.hotel.comun.ReglaNegocioException;
import es.ua.iw.hotel.correo.ServicioCorreo;
import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.modelo.TipoToken;
import es.ua.iw.hotel.modelo.Usuario;
import es.ua.iw.hotel.repositorio.ReservaRepository;
import es.ua.iw.hotel.repositorio.TokenAccesoRepository;
import es.ua.iw.hotel.repositorio.UsuarioRepository;
import es.ua.iw.hotel.reservas.ReservaService;
import es.ua.iw.hotel.seguridad.EnlacesAcceso;
import es.ua.iw.hotel.seguridad.SesionService;

/** Perfil: cambios parciales, enlace de contrasena y eliminacion de la cuenta (RF-31 a RF-34). */
class PerfilServiceTest {

    private final Clock reloj = Clock.fixed(Instant.parse("2026-12-08T10:00:00Z"), ZoneId.of("Europe/Madrid"));
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final ReservaRepository reservas = mock(ReservaRepository.class);
    private final TokenAccesoRepository tokens = mock(TokenAccesoRepository.class);
    private final EnlacesAcceso enlaces = mock(EnlacesAcceso.class);
    private final SesionService sesiones = mock(SesionService.class);
    private final ServicioCorreo correo = mock(ServicioCorreo.class);
    private final PerfilService servicio = new PerfilService(usuarios, reservas, mock(ReservaService.class), tokens,
            enlaces, sesiones, correo, reloj);

    @Test
    void soloCambiaLosCamposEnviadosYBorraLosVacios() {
        Usuario u = usuario(Rol.CLIENTE);
        u.setTelefono("+34 600 000 000");
        u.setCiudad("Elda");

        PerfilDto p = servicio.actualizar(4L, new PerfilPeticion(" Lucía ", null, "", LocalDate.of(1991, 9, 8), null,
                null, null, null, true));

        assertThat(p.nombre()).isEqualTo("Lucía");
        assertThat(p.apellidos()).isEqualTo("Martínez");
        assertThat(p.telefono()).isNull();
        assertThat(p.ciudad()).isEqualTo("Elda");
        assertThat(p.fechaNacimiento()).isEqualTo(LocalDate.of(1991, 9, 8));
        assertThat(p.aceptaBoletin()).isTrue();
    }

    @Test
    void pedirElCambioDeContrasenaEnviaUnEnlaceDeUnSoloUso() {
        usuario(Rol.CLIENTE);
        when(enlaces.crear(4L, TipoToken.RECUPERACION)).thenReturn("token-secreto");

        servicio.pedirCambioContrasena(4L);

        verify(correo).enviarRecuperacion("lucia@example.com", "Lucía", "token-secreto");
    }

    @Test
    void conReservasPendientesNoSePuedeEliminarLaCuenta() {
        usuario(Rol.CLIENTE);
        when(reservas.localizadoresPendientes(4L, reloj.instant())).thenReturn(List.of("IMP-2612-AAAAAA"));

        assertThatThrownBy(() -> servicio.eliminar(4L))
                .isInstanceOf(ConflictoException.class).hasMessageContaining("IMP-2612-AAAAAA");
        verify(sesiones, never()).cerrarTodas(any());
    }

    @Test
    void elPersonalNoEliminaSuCuentaDesdeElPerfil() {
        usuario(Rol.RECEPCION);

        assertThatThrownBy(() -> servicio.eliminar(4L)).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void eliminarBorraLosDatosPersonalesYCierraLasSesiones() {
        Usuario u = usuario(Rol.CLIENTE);
        u.setTelefono("+34 600 000 000");
        when(reservas.localizadoresPendientes(4L, reloj.instant())).thenReturn(List.of());

        servicio.eliminar(4L);

        assertThat(u.getNombre()).isEqualTo("Cliente");
        assertThat(u.getEmail()).isEqualTo("eliminado-4@anonimo.invalid");
        assertThat(u.getTelefono()).isNull();
        assertThat(u.getPasswordHash()).isNull();
        assertThat(u.getEstado()).isEqualTo(EstadoUsuario.DESACTIVADO);
        verify(tokens).borrarDeUsuario(4L);
        verify(sesiones).cerrarTodas(4L);
    }

    private Usuario usuario(Rol rol) {
        Usuario u = BeanUtils.instantiateClass(Usuario.class);
        ReflectionTestUtils.setField(u, "id", 4L);
        ReflectionTestUtils.setField(u, "nombre", "Lucía");
        ReflectionTestUtils.setField(u, "apellidos", "Martínez");
        ReflectionTestUtils.setField(u, "email", "lucia@example.com");
        ReflectionTestUtils.setField(u, "passwordHash", "$2a$hash");
        ReflectionTestUtils.setField(u, "rol", rol);
        ReflectionTestUtils.setField(u, "estado", EstadoUsuario.ACTIVO);
        when(usuarios.findById(4L)).thenReturn(Optional.of(u));
        return u;
    }
}
