package es.ua.iw.hotel.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Bytes de una foto subida. Separado de Foto para no cargarlos en los listados. */
@Entity
@Table(name = "foto_contenido")
public class FotoContenido {

    @Id
    @Column(name = "foto_id")
    private Long fotoId;

    @Column(nullable = false)
    private byte[] datos;

    protected FotoContenido() {
    }

    public FotoContenido(Long fotoId, byte[] datos) {
        this.fotoId = fotoId;
        this.datos = datos;
    }

    public Long getFotoId() {
        return fotoId;
    }

    public byte[] getDatos() {
        return datos;
    }
}
