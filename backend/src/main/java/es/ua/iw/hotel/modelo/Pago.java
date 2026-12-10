package es.ua.iw.hotel.modelo;

import java.math.BigDecimal;
import java.time.Instant;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Pago de una reserva, con tarjeta (TPVV) o en el hotel (RF-23). */
@Entity
@Table(name = "pago")
public class Pago {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reserva_id")
    private Reserva reserva;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "metodo_pago")
    private MetodoPago metodo;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "estado_pago")
    private EstadoPago estado;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal importe;

    @Column(name = "referencia_tpvv", length = 60)
    private String referenciaTpvv;

    @Column(nullable = false)
    private Instant fecha;

    /** Solo pagos con tarjeta: hasta cuando se puede completar (RF-15). */
    @Column(name = "caduca_en")
    private Instant caducaEn;

    protected Pago() {
    }

    Pago(Reserva reserva, MetodoPago metodo, BigDecimal importe, Instant fecha) {
        this.reserva = reserva;
        this.metodo = metodo;
        this.estado = EstadoPago.PENDIENTE;
        this.importe = importe;
        this.fecha = fecha;
    }

    static Pago cobrado(Reserva reserva, MetodoPago metodo, BigDecimal importe, Instant fecha) {
        Pago p = new Pago(reserva, metodo, importe, fecha);
        p.estado = EstadoPago.PAGADO;
        return p;
    }

    /** Marca este pago pendiente como cobrado en la fecha indicada (CU-22, RF-37). */
    public void marcarPagado(Instant fechaCobro) {
        this.estado = EstadoPago.PAGADO;
        this.fecha = fechaCobro;
    }

    /**
     * Al cancelar la reserva: lo cobrado se devuelve por el mismo metodo (RF-25) y lo pendiente
     * ya no se cobrara.
     */
    public void anularPorCancelacion() {
        if (estado == EstadoPago.PAGADO) {
            estado = EstadoPago.REEMBOLSADO;
        } else if (estado == EstadoPago.PENDIENTE || estado == EstadoPago.RECHAZADO) {
            estado = EstadoPago.CANCELADO;
        }
    }

    /** Si aun no se ha cobrado, el importe pasa a ser el total nuevo de la reserva modificada. */
    void ajustarImportePendiente(BigDecimal total) {
        if (estado == EstadoPago.PENDIENTE) {
            importe = total;
        }
    }

    public Long getId() {
        return id;
    }

    public MetodoPago getMetodo() {
        return metodo;
    }

    public EstadoPago getEstado() {
        return estado;
    }

    public BigDecimal getImporte() {
        return importe;
    }

    public String getReferenciaTpvv() {
        return referenciaTpvv;
    }

    public Instant getFecha() {
        return fecha;
    }

    public Instant getCaducaEn() {
        return caducaEn;
    }
}
