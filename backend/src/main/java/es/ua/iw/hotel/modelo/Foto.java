package es.ua.iw.hotel.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Foto de un espacio o de una instalacion, nunca de ambos (O-1). Es un fichero subido
 * (tipoMime y tamanoBytes, con los bytes en FotoContenido) o una imagen estatica de la web (url).
 */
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

    /** Solo en las imagenes estaticas de la web (p. ej. la foto provisional); nula en las subidas. */
    @Column(length = 300)
    private String url;

    /** Solo en las fotos subidas: tipo de la imagen (image/jpeg, image/png o image/webp). */
    @Column(name = "tipo_mime", length = 40)
    private String tipoMime;

    @Column(name = "tamano_bytes")
    private Integer tamanoBytes;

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

    public boolean isSubida() {
        return tipoMime != null;
    }

    public String getTipoMime() {
        return tipoMime;
    }

    public Integer getTamanoBytes() {
        return tamanoBytes;
    }

    /** Marca la foto como fichero subido (el contenido se guarda aparte, en FotoContenido). */
    public void marcarSubida(String tipoMime, int tamanoBytes) {
        this.url = null;
        this.tipoMime = tipoMime;
        this.tamanoBytes = tamanoBytes;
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
