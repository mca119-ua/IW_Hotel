package es.ua.iw.hotel.usuarios;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

import es.ua.iw.hotel.comun.ConflictoException;
import es.ua.iw.hotel.comun.RecursoNoEncontradoException;
import es.ua.iw.hotel.comun.ReglaNegocioException;
import es.ua.iw.hotel.correo.ServicioCorreo;
import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.Rol;
import es.ua.iw.hotel.modelo.TipoToken;
import es.ua.iw.hotel.modelo.Usuario;
import es.ua.iw.hotel.repositorio.BloqueoRepository;
import es.ua.iw.hotel.repositorio.EsperaActivacionRepository;
import es.ua.iw.hotel.repositorio.ReservaRepository;
import es.ua.iw.hotel.repositorio.TokenAccesoRepository;
import es.ua.iw.hotel.repositorio.UsuarioRepository;
import es.ua.iw.hotel.seguridad.EnlacesAcceso;
import es.ua.iw.hotel.seguridad.SesionService;
import es.ua.iw.hotel.usuarios.dto.UsuarioDto;
import es.ua.iw.hotel.usuarios.dto.UsuarioPeticion;

/** Reglas del mantenimiento de usuarios (#61). Los permisos y codigos HTTP, en UsuarioControllerTest. */
class UsuarioServiceTest {

    private static final long ELENA = 1;
    private static final long MARIA = 2;
    private static final long LUCIA = 4;

    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final ReservaRepository reservas = mock(ReservaRepository.class);
    private final BloqueoRepository bloqueos = mock(BloqueoRepository.class);
    private final TokenAccesoRepository tokens = mock(TokenAccesoRepository.class);
    private final EsperaActivacionRepository esperas = mock(EsperaActivacionRepository.class);
    private final EnlacesAcceso enlaces = mock(EnlacesAcceso.class);
    private final SesionService sesiones = mock(SesionService.class);
    private final ServicioCorreo correo = mock(ServicioCorreo.class);
    private final UsuarioService servicio = new UsuarioService(usuarios, reservas, bloqueos, tokens, esperas, enlaces,
            sesiones, correo);

    private Usuario elena;
    private Usuario maria;
    private Usuario lucia;

    @BeforeEach
    void cuentas() {
        elena = usuario(ELENA, "Elena", "Ortiz", "elena@hotel.example", Rol.WEBMASTER);
        maria = usuario(MARIA, "María", "Gil", "maria@hotel.example", Rol.RECEPCION);
        lucia = usuario(LUCIA, "Lucía", "Martínez Soler", "lucia@example.com", Rol.CLIENTE);
        when(usuarios.findAll(any(Sort.class))).thenReturn(List.of(maria, lucia, elena));
        when(usuarios.findByRolOrderById(Rol.WEBMASTER)).thenReturn(List.of(elena));
        when(enlaces.crear(anyLong(), any())).thenReturn("token");
    }

    @Test
    void filtraPorRolEstadoYPalabrasSinTildesNiMayusculas() {
        maria.desactivar();

        assertThat(ids(servicio.listar(null, null, " "))).containsExactly(MARIA, LUCIA, ELENA);
        assertThat(ids(servicio.listar(Rol.CLIENTE, null, null))).containsExactly(LUCIA);
        assertThat(ids(servicio.listar(null, EstadoUsuario.DESACTIVADO, null))).containsExactly(MARIA);
        assertThat(ids(servicio.listar(null, null, "MARTINEZ lucia"))).containsExactly(LUCIA);
        assertThat(ids(servicio.listar(null, null, "hotel.example"))).containsExactly(MARIA, ELENA);
        assertThat(ids(servicio.listar(Rol.CLIENTE, null, "maria"))).isEmpty();
    }

    @Test
    void crearEnviaElEnlaceDeActivacion() {
        when(usuarios.saveAndFlush(any())).thenAnswer(i -> {
            Usuario nuevo = i.getArgument(0);
            ReflectionTestUtils.setField(nuevo, "id", 12L);
            return nuevo;
        });

        UsuarioDto u = servicio.crear(new UsuarioPeticion(" Nuria ", "Campos", "Nuria@Hotel.example", Rol.RECEPCION,
                "", null, null, null, null, "Elda"));

        assertThat(u.nombre()).isEqualTo("Nuria");
        assertThat(u.email()).isEqualTo("nuria@hotel.example");
        assertThat(u.telefono()).isNull();
        assertThat(u.ciudad()).isEqualTo("Elda");
        assertThat(u.rol()).isEqualTo(Rol.RECEPCION);
        assertThat(u.estado()).isEqualTo(EstadoUsuario.PENDIENTE_ACTIVACION);
        verify(enlaces).crear(12L, TipoToken.ACTIVACION);
        verify(correo).enviarActivacion("nuria@hotel.example", "Nuria", "token");
    }

    @Test
    void elCorreoNoSeRepite() {
        assertThatThrownBy(() -> servicio.crear(peticion("lucia@example.com", Rol.CLIENTE)))
                .isInstanceOf(ConflictoException.class).hasMessageContaining("ese correo");
        assertThatThrownBy(() -> servicio.actualizar(MARIA, peticion("lucia@example.com", Rol.RECEPCION), ELENA))
                .isInstanceOf(ConflictoException.class);

        // Dos altas a la vez: lo impide la base de datos
        when(usuarios.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("email"));
        assertThatThrownBy(() -> servicio.crear(peticion("nuevo@example.com", Rol.CLIENTE)))
                .isInstanceOf(ConflictoException.class).hasMessageContaining("ese correo");
        verifyNoInteractions(correo);
    }

    @Test
    void cambiarDatosConservaLosOpcionalesQueNoSeEnvian() {
        lucia.setTelefono("+34 612 345 678");
        lucia.setCiudad("Elda");

        UsuarioDto u = servicio.actualizar(LUCIA, new UsuarioPeticion("Lucía", "Martínez", "lucia@example.com",
                Rol.CLIENTE, null, null, null, null, null, ""), ELENA);

        assertThat(u.apellidos()).isEqualTo("Martínez");
        assertThat(u.telefono()).isEqualTo("+34 612 345 678");
        assertThat(u.ciudad()).isNull();
        assertThat(u.emailConfirmado()).isTrue();
        verifyNoInteractions(sesiones, tokens, correo);
    }

    @Test
    void cambiarElRolCierraLasSesiones() {
        assertThat(servicio.actualizar(MARIA, peticion("maria@hotel.example", Rol.WEBMASTER), ELENA).rol())
                .isEqualTo(Rol.WEBMASTER);
        verify(sesiones).cerrarTodas(MARIA);
    }

    @Test
    void cambiarElCorreoAnulaLosEnlacesDelAnterior() {
        UsuarioDto u = servicio.actualizar(LUCIA, peticion("Nueva@example.com", Rol.CLIENTE), ELENA);

        assertThat(u.email()).isEqualTo("nueva@example.com");
        assertThat(u.emailConfirmado()).isFalse();
        verify(tokens).borrarDeUsuario(LUCIA);
        verify(esperas).invalidar(LUCIA);
        verifyNoInteractions(correo);
    }

    @Test
    void siEstabaPendienteElEnlaceVaAlCorreoNuevo() {
        pendiente(lucia);

        servicio.actualizar(LUCIA, peticion("nueva@example.com", Rol.CLIENTE), ELENA);

        verify(correo).enviarActivacion("nueva@example.com", "Nombre", "token");
    }

    @Test
    void desactivarCierraSesionesYAnulaEnlaces() {
        assertThat(servicio.cambiarEstado(LUCIA, EstadoUsuario.DESACTIVADO, ELENA).estado())
                .isEqualTo(EstadoUsuario.DESACTIVADO);
        verify(sesiones).cerrarTodas(LUCIA);
        verify(tokens).borrarDeUsuario(LUCIA);
        verify(esperas).invalidar(LUCIA);
    }

    @Test
    void activarDevuelveElAccesoSoloSiTeniaContrasena() {
        lucia.desactivar();
        assertThat(servicio.cambiarEstado(LUCIA, EstadoUsuario.ACTIVO, ELENA).estado()).isEqualTo(EstadoUsuario.ACTIVO);

        pendiente(maria);
        assertThatThrownBy(() -> servicio.cambiarEstado(MARIA, EstadoUsuario.ACTIVO, ELENA))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("elige su contraseña");
        maria.desactivar();
        assertThat(servicio.cambiarEstado(MARIA, EstadoUsuario.ACTIVO, ELENA).estado())
                .isEqualTo(EstadoUsuario.PENDIENTE_ACTIVACION);

        assertThatThrownBy(() -> servicio.cambiarEstado(LUCIA, EstadoUsuario.PENDIENTE_ACTIVACION, ELENA))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void unaCuentaEliminadaPorSuTitularNoSeRecupera() {
        lucia.anonimizar();

        assertThat(servicio.obtener(LUCIA).eliminado()).isTrue();
        assertThatThrownBy(() -> servicio.cambiarEstado(LUCIA, EstadoUsuario.ACTIVO, ELENA))
                .isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> servicio.actualizar(LUCIA, peticion("lucia@example.com", Rol.CLIENTE), ELENA))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void unWebmasterNoSeQuitaElAccesoASiMismo() {
        Usuario otro = usuario(9, "Otro", "Webmaster", "otro@hotel.example", Rol.WEBMASTER);
        when(usuarios.findByRolOrderById(Rol.WEBMASTER)).thenReturn(List.of(elena, otro));

        assertThatThrownBy(() -> servicio.cambiarEstado(ELENA, EstadoUsuario.DESACTIVADO, ELENA))
                .isInstanceOf(ConflictoException.class).hasMessageContaining("tu propia cuenta");
        assertThatThrownBy(() -> servicio.borrar(ELENA, ELENA)).isInstanceOf(ConflictoException.class);
        assertThatThrownBy(() -> servicio.actualizar(ELENA, peticion("elena@hotel.example", Rol.CLIENTE), ELENA))
                .isInstanceOf(ConflictoException.class);
        assertThat(elena.getEstado()).isEqualTo(EstadoUsuario.ACTIVO);
        assertThat(elena.getRol()).isEqualTo(Rol.WEBMASTER);
        // Sus demas datos si los puede cambiar
        assertThat(servicio.actualizar(ELENA, peticion("elena@hotel.example", Rol.WEBMASTER), ELENA).nombre())
                .isEqualTo("Nombre");
    }

    /** El autor pudo perder el acceso en otra peticion simultanea: manda lo que hay en la base de datos. */
    @Test
    void siempreQuedaOtroWebmasterActivo() {
        Usuario desactivado = usuario(9, "Otro", "Webmaster", "otro@hotel.example", Rol.WEBMASTER);
        desactivado.desactivar();
        when(usuarios.findByRolOrderById(Rol.WEBMASTER)).thenReturn(List.of(elena, desactivado));

        assertThatThrownBy(() -> servicio.cambiarEstado(ELENA, EstadoUsuario.DESACTIVADO, 9L))
                .isInstanceOf(ConflictoException.class).hasMessageContaining("único webmaster");
        assertThatThrownBy(() -> servicio.actualizar(ELENA, peticion("elena@hotel.example", Rol.CLIENTE), 9L))
                .isInstanceOf(ConflictoException.class);
        assertThatThrownBy(() -> servicio.borrar(ELENA, 9L)).isInstanceOf(ConflictoException.class);
        verify(usuarios, never()).delete(any());
    }

    @Test
    void conReservasOBloqueosNoSeBorra() {
        when(reservas.existsByClienteId(LUCIA)).thenReturn(true);
        assertThatThrownBy(() -> servicio.borrar(LUCIA, ELENA))
                .isInstanceOf(ConflictoException.class).hasMessageContaining("Desactiva la cuenta");

        when(reservas.existsByCreadaPorId(MARIA)).thenReturn(true);
        assertThatThrownBy(() -> servicio.borrar(MARIA, ELENA)).isInstanceOf(ConflictoException.class);
        when(reservas.existsByCreadaPorId(MARIA)).thenReturn(false);
        when(bloqueos.existsByCreadoPorId(MARIA)).thenReturn(true);
        assertThatThrownBy(() -> servicio.borrar(MARIA, ELENA)).isInstanceOf(ConflictoException.class);
        verify(usuarios, never()).delete(any());
    }

    @Test
    void sinHistorialSeBorra() {
        servicio.borrar(LUCIA, ELENA);
        verify(usuarios).delete(lucia);
    }

    @Test
    void elEnlaceDependeDelEstado() {
        servicio.reenviarEnlace(LUCIA);
        verify(enlaces).crear(LUCIA, TipoToken.RECUPERACION);
        verify(correo).enviarRecuperacion("lucia@example.com", "Lucía", "token");

        pendiente(maria);
        servicio.reenviarEnlace(MARIA);
        verify(correo).enviarActivacion("maria@hotel.example", "María", "token");

        lucia.desactivar();
        assertThatThrownBy(() -> servicio.reenviarEnlace(LUCIA)).isInstanceOf(ReglaNegocioException.class);
        verify(correo, never()).enviarActivacion(anyString(), eq("Lucía"), anyString());
    }

    @Test
    void siNoExisteLoDice() {
        assertThatThrownBy(() -> servicio.obtener(99L)).isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> servicio.borrar(99L, ELENA)).isInstanceOf(RecursoNoEncontradoException.class);
    }

    private Usuario usuario(long id, String nombre, String apellidos, String email, Rol rol) {
        Usuario u = Usuario.nuevoCliente(nombre, apellidos, email, null, null, null, null, null, null, false);
        ReflectionTestUtils.setField(u, "id", id);
        u.setRol(rol);
        u.fijarContrasena("hash");
        when(usuarios.findById(id)).thenReturn(Optional.of(u));
        when(usuarios.findByEmailIgnoreCase(email)).thenReturn(Optional.of(u));
        return u;
    }

    private static void pendiente(Usuario u) {
        ReflectionTestUtils.setField(u, "passwordHash", null);
        ReflectionTestUtils.setField(u, "estado", EstadoUsuario.PENDIENTE_ACTIVACION);
    }

    private static UsuarioPeticion peticion(String email, Rol rol) {
        return new UsuarioPeticion("Nombre", "Apellidos", email, rol, null, null, null, null, null, null);
    }

    private static List<Long> ids(List<UsuarioDto> lista) {
        return lista.stream().map(UsuarioDto::id).toList();
    }
}
