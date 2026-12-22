package es.ua.iw.hotel.modelo;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Registro a la espera de que se active la cuenta (RF-42). Solo se guarda el hash del identificador que tiene
 * la web. Sin usuario cuando el correo ya tenia cuenta: nunca se activa (RNF-07).
 */
@Entity
@Table(name = "espera_activacion")
public class EsperaActivacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id")
    private Long usuarioId;

    @Column(name = "identificador_hash", nullable = false, unique = true, length = 100)
    private String identificadorHash;

    @Column(name = "caduca_en", nullable = false)
    private Instant caducaEn;

    @Column(nullable = false)
    private boolean usada;

    protected EsperaActivacion() {
    }

    public EsperaActivacion(Long usuarioId, String identificadorHash, Instant caducaEn) {
        this.usuarioId = usuarioId;
        this.identificadorHash = identificadorHash;
        this.caducaEn = caducaEn;
    }

    public boolean esValida(Instant ahora) {
        return !usada && ahora.isBefore(caducaEn);
    }

    public Long getId() {
        return id;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public String getIdentificadorHash() {
        return identificadorHash;
    }

    public Instant getCaducaEn() {
        return caducaEn;
    }
}
