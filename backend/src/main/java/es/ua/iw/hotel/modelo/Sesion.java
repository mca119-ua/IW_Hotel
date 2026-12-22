package es.ua.iw.hotel.modelo;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Sesion abierta por un usuario al iniciar sesion (RF-31, RNF-06). El token JWT lleva el
 * identificador de la sesion; aqui solo se guarda su hash.
 */
@Entity
@Table(name = "sesion")
public class Sesion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(name = "token_hash", nullable = false, unique = true, length = 100)
    private String tokenHash;

    @Column(length = 160)
    private String dispositivo;

    @Column(length = 80)
    private String ubicacion;

    @Column(nullable = false)
    private boolean recordar;

    @Column(name = "creada_en", nullable = false)
    private Instant creadaEn;

    @Column(name = "ultima_actividad", nullable = false)
    private Instant ultimaActividad;

    @Column(name = "caduca_en", nullable = false)
    private Instant caducaEn;

    @Column(name = "cerrada_en")
    private Instant cerradaEn;

    protected Sesion() {
    }

    public Sesion(Long usuarioId, String tokenHash, String dispositivo, boolean recordar, Instant ahora,
            Instant caducaEn) {
        this.usuarioId = usuarioId;
        this.tokenHash = tokenHash;
        this.dispositivo = dispositivo;
        this.recordar = recordar;
        this.creadaEn = ahora;
        this.ultimaActividad = ahora;
        this.caducaEn = caducaEn;
    }

    public boolean estaAbierta(Instant ahora) {
        return cerradaEn == null && ahora.isBefore(caducaEn);
    }

    public void cerrar(Instant ahora) {
        if (cerradaEn == null) {
            cerradaEn = ahora;
        }
    }

    public void registrarActividad(Instant ahora) {
        ultimaActividad = ahora;
    }

    public Long getId() {
        return id;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public String getDispositivo() {
        return dispositivo;
    }

    public String getUbicacion() {
        return ubicacion;
    }

    public boolean isRecordar() {
        return recordar;
    }

    public Instant getCreadaEn() {
        return creadaEn;
    }

    public Instant getUltimaActividad() {
        return ultimaActividad;
    }

    public Instant getCaducaEn() {
        return caducaEn;
    }

    public Instant getCerradaEn() {
        return cerradaEn;
    }
}
