package es.ua.iw.hotel.modelo;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Bloqueo temporal de una habitacion o sala desde recepcion (CU-09, CU-10, RF-07). */
@Entity
@Table(name = "bloqueo")
public class Bloqueo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "espacio_id")
    private Espacio espacio;

    @Column(nullable = false)
    private Instant desde;

    @Column(nullable = false)
    private Instant hasta;

    @Column(nullable = false, length = 200)
    private String motivo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "creado_por")
    private Usuario creadoPor;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    @Column(name = "liberado_en")
    private Instant liberadoEn;

    protected Bloqueo() {
    }

    public Bloqueo(Espacio espacio, Instant desde, Instant hasta, String motivo, Usuario creadoPor, Instant creadoEn) {
        this.espacio = espacio;
        this.desde = desde;
        this.hasta = hasta;
        this.motivo = motivo.strip();
        this.creadoPor = creadoPor;
        this.creadoEn = creadoEn;
    }

    /** Desbloquea el espacio: deja de contar en la disponibilidad (CU-10). */
    public void liberar(Instant ahora) {
        this.liberadoEn = ahora;
    }

    public boolean estaActivo() {
        return liberadoEn == null;
    }

    public Long getId() {
        return id;
    }

    public Espacio getEspacio() {
        return espacio;
    }

    public Instant getDesde() {
        return desde;
    }

    public Instant getHasta() {
        return hasta;
    }

    public String getMotivo() {
        return motivo;
    }

    public Usuario getCreadoPor() {
        return creadoPor;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public Instant getLiberadoEn() {
        return liberadoEn;
    }
}
