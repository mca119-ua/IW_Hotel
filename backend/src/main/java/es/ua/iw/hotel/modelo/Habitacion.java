package es.ua.iw.hotel.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/** Habitacion concreta. Su id es el del espacio. */
@Entity
@Table(name = "habitacion")
public class Habitacion {

    @Id
    @Column(name = "espacio_id")
    private Long id;

    @MapsId
    @OneToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "espacio_id")
    private Espacio espacio;

    @Column(nullable = false, unique = true)
    private int numero;

    @Column(nullable = false)
    private int planta;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "tipo_id")
    private TipoHabitacion tipo;

    @Column(nullable = false)
    private int plazas;

    @Column(length = 40)
    private String vistas;

    @Column(name = "superficie_m2")
    private Integer superficieM2;

    protected Habitacion() {
    }

    public Habitacion(Espacio espacio) {
        this.espacio = espacio;
    }

    public Long getId() {
        return id;
    }

    public Espacio getEspacio() {
        return espacio;
    }

    public boolean isActiva() {
        return espacio.isActivo();
    }

    public int getNumero() {
        return numero;
    }

    public void setNumero(int numero) {
        this.numero = numero;
    }

    public int getPlanta() {
        return planta;
    }

    public void setPlanta(int planta) {
        this.planta = planta;
    }

    public TipoHabitacion getTipo() {
        return tipo;
    }

    public void setTipo(TipoHabitacion tipo) {
        this.tipo = tipo;
    }

    public int getPlazas() {
        return plazas;
    }

    public void setPlazas(int plazas) {
        this.plazas = plazas;
    }

    public String getVistas() {
        return vistas;
    }

    public void setVistas(String vistas) {
        this.vistas = vistas;
    }

    public Integer getSuperficieM2() {
        return superficieM2;
    }

    public void setSuperficieM2(Integer superficieM2) {
        this.superficieM2 = superficieM2;
    }
}
