package es.ua.iw.hotel.modelo;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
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

    /** Partes devueltas al cambiar las fechas; se cargan por lotes en los listados. */
    @OneToMany(mappedBy = "pago", cascade = CascadeType.ALL)
    @OrderBy("id")
    @BatchSize(size = 50)
    private List<Devolucion> devoluciones = new ArrayList<>();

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
     * Al cancelar la reserva: lo que queda cobrado se devuelve por el mismo metodo (RF-25) y lo
     * pendiente ya no se cobrara.
     */
    public void anularPorCancelacion() {
        if (estado == EstadoPago.PAGADO) {
            estado = EstadoPago.REEMBOLSADO;
        } else if (estado == EstadoPago.PENDIENTE || estado == EstadoPago.RECHAZADO) {
            estado = EstadoPago.CANCELADO;
        }
    }

    /** Si aun no se ha cobrado, el importe pasa a ser lo que falta por cobrar. */
    void ajustarImportePendiente(BigDecimal falta) {
        if (estado == EstadoPago.PENDIENTE) {
            importe = falta;
        }
    }

    /** Devuelve como mucho el importe indicado, sin pasar de lo que queda cobrado. Dice cuanto ha devuelto. */
    BigDecimal devolverHasta(BigDecimal maximo, Instant ahora) {
        BigDecimal parte = maximo.min(importeCobrado());
        if (parte.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        devoluciones.add(new Devolucion(this, parte, ahora));
        return parte;
    }

    /** Lo que el hotel conserva de este pago: lo cobrado menos lo devuelto. */
    public BigDecimal importeCobrado() {
        return estado == EstadoPago.PAGADO ? importe.subtract(sumaDevoluciones()) : BigDecimal.ZERO;
    }

    /** Lo devuelto de este pago: entero si se cancelo la reserva o solo las partes por cambios de fechas. */
    public BigDecimal importeDevuelto() {
        return estado == EstadoPago.REEMBOLSADO ? importe : sumaDevoluciones();
    }

    private BigDecimal sumaDevoluciones() {
        return devoluciones.stream().map(Devolucion::getImporte).reduce(BigDecimal.ZERO, BigDecimal::add);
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

    public List<Devolucion> getDevoluciones() {
        return devoluciones;
    }
}
