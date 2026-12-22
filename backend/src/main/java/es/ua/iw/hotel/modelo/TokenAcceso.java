package es.ua.iw.hotel.modelo;

import java.time.Instant;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Enlace de un solo uso con caducidad (activacion o recuperacion). Solo se guarda el hash del token (RF-06). */
@Entity
@Table(name = "token_acceso")
public class TokenAcceso {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(name = "token_hash", nullable = false, unique = true, length = 100)
    private String tokenHash;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "tipo_token")
    private TipoToken tipo;

    @Column(name = "caduca_en", nullable = false)
    private Instant caducaEn;

    @Column(nullable = false)
    private boolean usado;

    protected TokenAcceso() {
    }

    public TokenAcceso(Long usuarioId, String tokenHash, TipoToken tipo, Instant caducaEn) {
        this.usuarioId = usuarioId;
        this.tokenHash = tokenHash;
        this.tipo = tipo;
        this.caducaEn = caducaEn;
    }

    public boolean esValido(Instant ahora) {
        return !usado && ahora.isBefore(caducaEn);
    }

    public void marcarUsado() {
        usado = true;
    }

    public Long getId() {
        return id;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public TipoToken getTipo() {
        return tipo;
    }

    public Instant getCaducaEn() {
        return caducaEn;
    }

    public boolean isUsado() {
        return usado;
    }
}
