package es.ua.iw.hotel.recepcion;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.ua.iw.hotel.comun.ConflictoException;
import es.ua.iw.hotel.comun.OcupacionEspacios;
import es.ua.iw.hotel.comun.RecursoNoEncontradoException;
import es.ua.iw.hotel.comun.ReglaNegocioException;
import es.ua.iw.hotel.correo.ServicioCorreo;
import es.ua.iw.hotel.disponibilidad.PeriodoReserva;
import es.ua.iw.hotel.modelo.Bloqueo;
import es.ua.iw.hotel.modelo.Espacio;
import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.Reserva;
import es.ua.iw.hotel.modelo.TipoEspacio;
import es.ua.iw.hotel.modelo.TipoToken;
import es.ua.iw.hotel.modelo.Usuario;
import es.ua.iw.hotel.recepcion.dto.BloqueoDto;
import es.ua.iw.hotel.recepcion.dto.BloqueoPeticion;
import es.ua.iw.hotel.recepcion.dto.DatosClienteRecepcion;
import es.ua.iw.hotel.recepcion.dto.ReservaRecepcionDto;
import es.ua.iw.hotel.recepcion.dto.ReservaRecepcionPeticion;
import es.ua.iw.hotel.repositorio.BloqueoRepository;
import es.ua.iw.hotel.repositorio.EspacioRepository;
import es.ua.iw.hotel.repositorio.HabitacionRepository;
import es.ua.iw.hotel.repositorio.ReservaRepository;
import es.ua.iw.hotel.repositorio.SalaRepository;
import es.ua.iw.hotel.repositorio.UsuarioRepository;
import es.ua.iw.hotel.reservas.ReservaService;
import es.ua.iw.hotel.reservas.dto.ReservaDto;
import es.ua.iw.hotel.seguridad.EnlacesAcceso;

/**
 * Reservas presenciales/telefonicas y bloqueos de espacios desde recepcion (CU-06 a CU-10,
 * RF-05, RF-07, RF-24, RF-26).
 */
@Service
@Transactional
public class RecepcionService {

    private final ReservaService reservaService;
    private final ReservaRepository reservas;
    private final BloqueoRepository bloqueos;
    private final EspacioRepository espacios;
    private final HabitacionRepository habitaciones;
    private final SalaRepository salas;
    private final UsuarioRepository usuarios;
    private final OcupacionEspacios ocupacion;
    private final EnlacesAcceso enlaces;
    private final ServicioCorreo correo;
    private final Clock reloj;

    public RecepcionService(ReservaService reservaService, ReservaRepository reservas, BloqueoRepository bloqueos,
            EspacioRepository espacios, HabitacionRepository habitaciones, SalaRepository salas,
            UsuarioRepository usuarios, OcupacionEspacios ocupacion, EnlacesAcceso enlaces, ServicioCorreo correo,
            Clock reloj) {
        this.reservaService = reservaService;
        this.reservas = reservas;
        this.bloqueos = bloqueos;
        this.espacios = espacios;
        this.habitaciones = habitaciones;
        this.salas = salas;
        this.usuarios = usuarios;
        this.ocupacion = ocupacion;
        this.enlaces = enlaces;
        this.correo = correo;
        this.reloj = reloj;
    }

    /**
     * Crea una reserva presencial o telefonica (CU-06). Si el cliente ya existe (por correo o telefono),
     * reutiliza su cuenta; si no, crea una cuenta nueva pendiente de activacion y envia el enlace de un
     * solo uso por correo (CU-07, CU-08, RF-05).
     */
    public ReservaRecepcionDto crearReserva(ReservaRecepcionPeticion p, Long recepcionistaId) {
        Usuario recepcionista = usuarios.findById(recepcionistaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", recepcionistaId));

        ClienteResuelto cliente = resolverOCrearCliente(p.cliente());
        ReservaDto reserva = reservaService.crearDesdeRecepcion(p.aReservaPeticion(), p.habitacionId(),
                cliente.usuario(), recepcionista, p.debeEnviarCorreo());

        return new ReservaRecepcionDto(reserva, ReservaRecepcionDto.ResumenUsuario.de(cliente.usuario()),
                ReservaRecepcionDto.ResumenUsuario.de(recepcionista), cliente.nuevo());
    }

    /**
     * Bloquea un espacio entre dos instantes (CU-09, RF-07). Rechaza con 409 listando las reservas
     * afectadas si hay reservas activas solapadas en ese periodo.
     */
    public BloqueoDto crearBloqueo(BloqueoPeticion p, Long recepcionistaId) {
        Instant ahora = reloj.instant();
        Instant desde = p.desde().toInstant();
        Instant hasta = p.hasta().toInstant();
        if (!hasta.isAfter(desde)) {
            throw new ReglaNegocioException("La fecha de fin del bloqueo debe ser posterior a la de inicio.");
        }
        if (!hasta.isAfter(ahora)) {
            throw new ReglaNegocioException("No se puede crear un bloqueo en fechas pasadas.");
        }

        Usuario recepcionista = usuarios.findById(recepcionistaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", recepcionistaId));
        Espacio espacio = espacios.findById(p.espacioId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Espacio", p.espacioId()));

        ocupacion.bloquear(List.of(espacio.getId()));

        List<Reserva> solapadas = reservas.findActivasSolapadas(espacio.getId(), desde, hasta, ahora);
        if (!solapadas.isEmpty()) {
            List<BloqueoConflictoException.ReservaAfectada> afectadas = solapadas.stream()
                    .map(r -> new BloqueoConflictoException.ReservaAfectada(r.getLocalizador(), r.getEstado(),
                            enHotel(r.getInicio()), enHotel(r.getFin()),
                            r.getCliente().getNombre() + " " + r.getCliente().getApellidos()))
                    .toList();
            String lista = afectadas.stream().map(BloqueoConflictoException.ReservaAfectada::localizador)
                    .collect(Collectors.joining(", "));
            throw new BloqueoConflictoException(
                    "No se puede bloquear el espacio porque tiene reservas activas en esas fechas: " + lista + ".",
                    afectadas);
        }

        if (!bloqueos.findActivosSolapados(espacio.getId(), desde, hasta).isEmpty()) {
            throw new ConflictoException("El espacio ya tiene un bloqueo activo en esas fechas.");
        }

        Bloqueo bloqueo = new Bloqueo(espacio, desde, hasta, p.motivo(), recepcionista, ahora);
        try {
            bloqueo = bloqueos.saveAndFlush(bloqueo);
        } catch (DataIntegrityViolationException e) {
            throw new ConflictoException("El espacio ya tiene un bloqueo activo en esas fechas.");
        }
        return aBloqueoDto(bloqueo);
    }

    /** Desbloquea un espacio activo para devolverlo a la disponibilidad (CU-10). */
    public void desbloquear(Long bloqueoId) {
        Bloqueo bloqueo = bloqueos.findByIdAndLiberadoEnIsNull(bloqueoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Bloqueo", bloqueoId));
        bloqueo.liberar(reloj.instant());
    }

    private ClienteResuelto resolverOCrearCliente(DatosClienteRecepcion datos) {
        String email = datos.email().strip();
        Optional<Usuario> existente = usuarios.findByEmailIgnoreCase(email);
        if (existente.isEmpty() && datos.telefono() != null && !datos.telefono().isBlank()) {
            existente = usuarios.findFirstByTelefono(datos.telefono().strip());
        }
        if (existente.isPresent()) {
            Usuario u = existente.get();
            if (u.getEstado() == EstadoUsuario.DESACTIVADO) {
                throw new ReglaNegocioException("La cuenta de este cliente está desactivada.");
            }
            return new ClienteResuelto(u, false);
        }

        Usuario nuevo = usuarios.save(Usuario.nuevoCliente(datos.nombre(), datos.apellidos(), email,
                datos.telefono() == null || datos.telefono().isBlank() ? null : datos.telefono(),
                datos.fechaNacimiento(), datos.nacionalidad(), datos.paisResidencia(), datos.codigoPostal(),
                datos.ciudad(), false));
        String token = enlaces.crear(nuevo.getId(), TipoToken.ACTIVACION);
        correo.enviarActivacion(nuevo.getEmail(), nuevo.getNombre(), token);
        return new ClienteResuelto(nuevo, true);
    }

    public BloqueoDto aBloqueoDto(Bloqueo b) {
        Espacio e = b.getEspacio();
        Usuario autor = b.getCreadoPor();
        return new BloqueoDto(b.getId(), e.getId(), e.getTipo(), nombreEspacio(e), enHotel(b.getDesde()),
                enHotel(b.getHasta()), b.getMotivo(), autor.getId(), autor.getNombre() + " " + autor.getApellidos(),
                enHotel(b.getCreadoEn()), enHotel(b.getLiberadoEn()));
    }

    private String nombreEspacio(Espacio espacio) {
        if (espacio.getTipo() == TipoEspacio.HABITACION) {
            return habitaciones.findById(espacio.getId()).map(h -> "Habitación " + h.getNumero()).orElse("Habitación");
        }
        return salas.findById(espacio.getId()).map(s -> s.getNombre()).orElse("Sala");
    }

    private static OffsetDateTime enHotel(Instant instante) {
        return instante == null ? null : instante.atZone(PeriodoReserva.ZONA_HOTEL).toOffsetDateTime();
    }

    private record ClienteResuelto(Usuario usuario, boolean nuevo) {
    }
}
