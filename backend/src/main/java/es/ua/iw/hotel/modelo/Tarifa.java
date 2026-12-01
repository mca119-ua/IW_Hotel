package es.ua.iw.hotel.modelo;

import java.math.BigDecimal;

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

/** Precio de un espacio para un nivel de temporada: por noche (habitacion) o por hora (sala). */
@Entity
@Table(name = "tarifa")
public class Tarifa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "espacio_id", nullable = false)
    private Long espacioId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "nivel_temporada")
    private NivelTemporada nivel;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal precio;

    protected Tarifa() {
    }

    public Tarifa(Long espacioId, NivelTemporada nivel, BigDecimal precio) {
        this.espacioId = espacioId;
        this.nivel = nivel;
        this.precio = precio;
    }

    public Long getId() {
        return id;
    }

    public Long getEspacioId() {
        return espacioId;
    }

    public NivelTemporada getNivel() {
        return nivel;
    }

    public BigDecimal getPrecio() {
        return precio;
    }

    public void setPrecio(BigDecimal precio) {
        this.precio = precio;
    }
}
