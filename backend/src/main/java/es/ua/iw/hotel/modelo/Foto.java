package es.ua.iw.hotel.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Foto de un espacio o de una instalacion, nunca de ambos (O-1). */
@Entity
@Table(name = "foto")
public class Foto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "espacio_id")
    private Long espacioId;

    @Column(name = "instalacion_id")
    private Long instalacionId;

    @Column(nullable = false, length = 300)
    private String url;

    @Column(nullable = false)
    private int orden;

    @Column(nullable = false)
    private boolean principal;

    protected Foto() {
    }

    public static Foto deEspacio(Long espacioId) {
        Foto f = new Foto();
        f.espacioId = espacioId;
        return f;
    }

    public static Foto deInstalacion(Long instalacionId) {
        Foto f = new Foto();
        f.instalacionId = instalacionId;
        return f;
    }

    public Long getId() {
        return id;
    }

    public Long getEspacioId() {
        return espacioId;
    }

    public Long getInstalacionId() {
        return instalacionId;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public int getOrden() {
        return orden;
    }

    public void setOrden(int orden) {
        this.orden = orden;
    }

    public boolean isPrincipal() {
        return principal;
    }

    public void setPrincipal(boolean principal) {
        this.principal = principal;
    }
}
