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

/** Regimen de habitacion o servicio de sala (O-2). */
@Entity
@Table(name = "suplemento")
public class Suplemento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "tipo_espacio")
    private TipoEspacio ambito;

    @Column(nullable = false, length = 80)
    private String nombre;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal precio;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "unidad_suplemento")
    private UnidadSuplemento unidad;

    protected Suplemento() {
    }

    public Suplemento(TipoEspacio ambito, String nombre, BigDecimal precio, UnidadSuplemento unidad) {
        this.ambito = ambito;
        this.nombre = nombre;
        this.precio = precio;
        this.unidad = unidad;
    }

    public Long getId() {
        return id;
    }

    public TipoEspacio getAmbito() {
        return ambito;
    }

    public void setAmbito(TipoEspacio ambito) {
        this.ambito = ambito;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public BigDecimal getPrecio() {
        return precio;
    }

    public void setPrecio(BigDecimal precio) {
        this.precio = precio;
    }

    public UnidadSuplemento getUnidad() {
        return unidad;
    }

    public void setUnidad(UnidadSuplemento unidad) {
        this.unidad = unidad;
    }
}
