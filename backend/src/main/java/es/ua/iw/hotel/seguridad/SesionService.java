package es.ua.iw.hotel.seguridad;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.ua.iw.hotel.modelo.EstadoUsuario;
import es.ua.iw.hotel.modelo.Sesion;
import es.ua.iw.hotel.repositorio.SesionRepository;
import es.ua.iw.hotel.repositorio.UsuarioRepository;
import es.ua.iw.hotel.seguridad.dto.SesionDto;
import es.ua.iw.hotel.seguridad.dto.SesionInfo;

/**
 * Sesiones de usuario (tabla sesion). Cada token JWT lleva el identificador de su sesion (claim «sid»);
 * en la BD solo se guarda su hash SHA-256. Una sesion deja de valer al cerrarla, al caducar, por
 * inactividad (solo sin «Recordarme», RNF-06) o si la cuenta deja de estar activa.
 */
@Service
public class SesionService {

    /** Para no escribir en la BD en cada peticion, la actividad se actualiza como mucho cada minuto. */
    static final Duration PRECISION_ACTIVIDAD = Duration.ofMinutes(1);

    /** Sesion recien abierta: el identificador va en el token y nunca se guarda tal cual. */
    public record SesionAbierta(String sid, Sesion sesion) {
    }

    private final SesionRepository sesiones;
    private final UsuarioRepository usuarios;
    private final Clock reloj;
    private final Duration duracion;
    private final Duration duracionRecordar;
    private final Duration inactividadMaxima;
    private final SecureRandom aleatorio = new SecureRandom();

    public SesionService(SesionRepository sesiones, UsuarioRepository usuarios, Clock reloj,
            @Value("${hotel.sesion.duracion:PT8H}") Duration duracion,
            @Value("${hotel.sesion.duracion-recordar:P30D}") Duration duracionRecordar,
            @Value("${hotel.sesion.inactividad-maxima:PT30M}") Duration inactividadMaxima) {
        this.sesiones = sesiones;
        this.usuarios = usuarios;
        this.reloj = reloj;
        this.duracion = duracion;
        this.duracionRecordar = duracionRecordar;
        this.inactividadMaxima = inactividadMaxima;
    }

    @Transactional
    public SesionAbierta abrir(Long usuarioId, boolean recordar, String userAgent) {
        byte[] bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        String sid = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant ahora = reloj.instant();
        Sesion s = new Sesion(usuarioId, hash(sid), DescripcionDispositivo.de(userAgent), recordar, ahora,
                ahora.plus(recordar ? duracionRecordar : duracion));
        return new SesionAbierta(sid, sesiones.save(s));
    }

    /**
     * Comprueba en cada peticion que la sesion del token sigue valiendo y registra la actividad.
     * Si ha pasado demasiado tiempo sin actividad (sin «Recordarme»), la cierra.
     */
    @Transactional
    public boolean validar(String sid) {
        if (sid == null || sid.isBlank()) {
            return false;
        }
        Sesion s = sesiones.findByTokenHash(hash(sid)).orElse(null);
        Instant ahora = reloj.instant();
        if (s == null || !s.estaAbierta(ahora)) {
            return false;
        }
        if (!s.isRecordar() && s.getUltimaActividad().plus(inactividadMaxima).isBefore(ahora)) {
            s.cerrar(ahora);
            return false;
        }
        boolean cuentaActiva = usuarios.findById(s.getUsuarioId())
                .map(u -> u.getEstado() == EstadoUsuario.ACTIVO).orElse(false);
        if (!cuentaActiva) {
            s.cerrar(ahora);
            return false;
        }
        if (s.getUltimaActividad().plus(PRECISION_ACTIVIDAD).isBefore(ahora)) {
            s.registrarActividad(ahora);
        }
        return true;
    }

    /** Cierra la sesion del token (cerrar sesion). Cerrar una sesion ya cerrada no hace nada. */
    @Transactional
    public void cerrar(String sid) {
        if (sid != null) {
            sesiones.findByTokenHash(hash(sid)).ifPresent(s -> s.cerrar(reloj.instant()));
        }
    }

    /** Cierra todas las sesiones abiertas del usuario (p. ej. al cambiar la contrasena, RF-31). */
    @Transactional
    public int cerrarTodas(Long usuarioId) {
        return sesiones.cerrarTodas(usuarioId, reloj.instant());
    }

    /** Sesiones abiertas del usuario (sin las caducadas ni las cerradas por inactividad), la mas reciente primero. */
    @Transactional(readOnly = true)
    public List<SesionDto> abiertas(Long usuarioId, String sidActual) {
        Instant ahora = reloj.instant();
        String actual = sidActual == null ? null : hash(sidActual);
        return sesiones.findByUsuarioIdAndCerradaEnIsNullOrderByUltimaActividadDesc(usuarioId).stream()
                .filter(s -> s.estaAbierta(ahora))
                .filter(s -> s.isRecordar() || !s.getUltimaActividad().plus(inactividadMaxima).isBefore(ahora))
                .map(s -> new SesionDto(s.getId(), s.getDispositivo(), s.isRecordar(), s.getCreadaEn(),
                        s.getUltimaActividad(), s.getCaducaEn(), s.getTokenHash().equals(actual)))
                .toList();
    }

    /** Cierra una sesion del usuario. Devuelve false si no existe o es de otro usuario. */
    @Transactional
    public boolean cerrarDeUsuario(Long usuarioId, Long sesionId) {
        return sesiones.findById(sesionId)
                .filter(s -> s.getUsuarioId().equals(usuarioId))
                .map(s -> {
                    s.cerrar(reloj.instant());
                    return true;
                })
                .orElse(false);
    }

    /** Cierra todas las sesiones del usuario menos la de la peticion (RF-31). */
    @Transactional
    public int cerrarOtras(Long usuarioId, String sidActual) {
        String actual = sidActual == null ? "" : hash(sidActual);
        Instant ahora = reloj.instant();
        int cerradas = 0;
        for (Sesion s : sesiones.findByUsuarioIdAndCerradaEnIsNullOrderByUltimaActividadDesc(usuarioId)) {
            if (!s.getTokenHash().equals(actual)) {
                s.cerrar(ahora);
                cerradas++;
            }
        }
        return cerradas;
    }

    public SesionInfo info(Sesion s) {
        return new SesionInfo(s.isRecordar(), s.getCaducaEn(), s.isRecordar() ? null : inactividadMaxima.toSeconds());
    }

    static String hash(String sid) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(sid.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }
}
