package es.ua.iw.hotel.modelo;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Precio de un tipo de habitacion (por noche) o de una sala (por hora) en una temporada.
 * Lleva el tipo de habitacion o la sala, nunca ambos.
 */
@Entity
@Table(name = "tarifa")
public class Tarifa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "temporada_id")
    private Temporada temporada;

    @Column(name = "tipo_habitacion_id")
    private Long tipoHabitacionId;

    @Column(name = "sala_id")
    private Long salaId;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal precio;

    protected Tarifa() {
    }

    public static Tarifa deTipoHabitacion(Long tipoHabitacionId, Temporada temporada, BigDecimal precio) {
        Tarifa t = new Tarifa();
        t.tipoHabitacionId = tipoHabitacionId;
        t.temporada = temporada;
        t.precio = precio;
        return t;
    }

    public static Tarifa deSala(Long salaId, Temporada temporada, BigDecimal precio) {
        Tarifa t = new Tarifa();
        t.salaId = salaId;
        t.temporada = temporada;
        t.precio = precio;
        return t;
    }

    public Long getId() {
        return id;
    }

    public Temporada getTemporada() {
        return temporada;
    }

    public NivelTemporada getNivel() {
        return temporada.getNivel();
    }

    public Long getTipoHabitacionId() {
        return tipoHabitacionId;
    }

    public Long getSalaId() {
        return salaId;
    }

    public BigDecimal getPrecio() {
        return precio;
    }

    public void setPrecio(BigDecimal precio) {
        this.precio = precio;
    }
}
