package es.ua.iw.hotel.modelo;

import java.util.LinkedHashSet;
import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

/** Sala de conferencias. Su id es el del espacio. */
@Entity
@Table(name = "sala")
public class Sala {

    @Id
    @Column(name = "espacio_id")
    private Long id;

    @MapsId
    @OneToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "espacio_id")
    private Espacio espacio;

    @Column(nullable = false, unique = true, length = 80)
    private String nombre;

    @Column(nullable = false)
    private int aforo;

    @Column(nullable = false, length = 500)
    private String descripcion;

    @Column(name = "superficie_m2")
    private Integer superficieM2;

    /** Equipamiento de la sala, para filtrar la busqueda (RF-04). */
    @ElementCollection
    @CollectionTable(name = "sala_equipamiento", joinColumns = @JoinColumn(name = "sala_id"))
    @Column(name = "nombre", length = 60)
    @OrderBy
    private Set<String> equipamiento = new LinkedHashSet<>();

    /** Servicios adicionales que se pueden elegir al reservarla (RF-41). */
    @ManyToMany
    @JoinTable(name = "sala_suplemento",
            joinColumns = @JoinColumn(name = "sala_id"),
            inverseJoinColumns = @JoinColumn(name = "suplemento_id"))
    @OrderBy("id")
    private Set<Suplemento> servicios = new LinkedHashSet<>();

    protected Sala() {
    }

    public Sala(Espacio espacio) {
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

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public int getAforo() {
        return aforo;
    }

    public void setAforo(int aforo) {
        this.aforo = aforo;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public Integer getSuperficieM2() {
        return superficieM2;
    }

    public void setSuperficieM2(Integer superficieM2) {
        this.superficieM2 = superficieM2;
    }

    public Set<String> getEquipamiento() {
        return equipamiento;
    }

    public Set<Suplemento> getServicios() {
        return servicios;
    }
}
