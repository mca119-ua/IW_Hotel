package es.ua.iw.hotel.modelo;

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

/**
 * Temporada (baja, media o alta). Sus fechas estan en TemporadaPeriodo y sus precios en Tarifa,
 * uno por tipo de habitacion o sala. Son tres filas fijas que crea la migracion V4.
 */
@Entity
@Table(name = "temporada")
public class Temporada {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, unique = true, columnDefinition = "nivel_temporada")
    private NivelTemporada nivel;

    @Column(nullable = false, length = 40)
    private String nombre;

    protected Temporada() {
    }

    public Temporada(NivelTemporada nivel, String nombre) {
        this.nivel = nivel;
        this.nombre = nombre;
    }

    public Long getId() {
        return id;
    }

    public NivelTemporada getNivel() {
        return nivel;
    }

    public String getNombre() {
        return nombre;
    }
}
