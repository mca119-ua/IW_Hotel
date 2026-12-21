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

    /** Numero de factura del ultimo intento de cobro en el TPVV; nulo si el cobro no pasa por el. */
    @Column(name = "factura_tpvv", length = 30)
    private String facturaTpvv;

    @Column(name = "intentos_tpvv", nullable = false)
    private int intentosTpvv;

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

    /** Pago con tarjeta que hay que completar antes de {@code caducaEn} (RF-15). */
    static Pago conTarjeta(Reserva reserva, BigDecimal importe, Instant fecha, Instant caducaEn) {
        Pago p = new Pago(reserva, MetodoPago.TARJETA_TPVV, importe, fecha);
        p.caducaEn = caducaEn;
        return p;
    }

    /**
     * Factura con la que hay que cobrar. Si el intento anterior quedo sin respuesta se repite la suya, para no
     * cobrar dos veces; si se rechazo, se usa una nueva.
     */
    public String iniciarIntento() {
        if (!cobroSinRespuesta()) {
            intentosTpvv++;
            facturaTpvv = reserva.getLocalizador() + "-" + intentosTpvv;
            estado = EstadoPago.PENDIENTE;
        }
        return facturaTpvv;
    }

    public void aprobar(String transaccion, Instant ahora) {
        referenciaTpvv = transaccion;
        marcarPagado(ahora);
    }

    public void rechazar() {
        estado = EstadoPago.RECHAZADO;
    }

    private boolean cobroSinRespuesta() {
        return estado == EstadoPago.PENDIENTE && facturaTpvv != null;
    }

    /** Marca este pago pendiente como cobrado en la fecha indicada (CU-22, RF-37). */
    public void marcarPagado(Instant fechaCobro) {
        this.estado = EstadoPago.PAGADO;
        this.fecha = fechaCobro;
    }

    /**
     * Al cancelar la reserva: lo que queda cobrado se devuelve por el mismo metodo (RF-25) y lo
     * pendiente ya no se cobrara. Un pago cobrado por el TPVV sigue PAGADO hasta que este lo devuelve, y un
     * cobro sin respuesta sigue PENDIENTE hasta saber si se hizo.
     */
    public void anularPorCancelacion(Instant ahora) {
        if (estado == EstadoPago.PAGADO && facturaTpvv != null) {
            devolverHasta(importeCobrado(), ahora);
            alCompletarDevolucion();
        } else if (estado == EstadoPago.PAGADO) {
            estado = EstadoPago.REEMBOLSADO;
        } else if (estado == EstadoPago.RECHAZADO || (estado == EstadoPago.PENDIENTE && !cobroSinRespuesta())) {
            estado = EstadoPago.CANCELADO;
        }
    }

    /** Pasa a REEMBOLSADO cuando la reserva esta cancelada y no queda nada por devolver. */
    void alCompletarDevolucion() {
        if (estado == EstadoPago.PAGADO && reserva.getEstado() == EstadoReserva.CANCELADA
                && importeCobrado().signum() == 0 && importeEnDevolucion().signum() == 0) {
            estado = EstadoPago.REEMBOLSADO;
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
        devoluciones.add(new Devolucion(this, parte, ahora, facturaTpvv != null));
        return parte;
    }

    /** Lo que el hotel conserva de este pago: lo cobrado menos lo devuelto. */
    public BigDecimal importeCobrado() {
        return estado == EstadoPago.PAGADO ? importe.subtract(sumaDevoluciones()) : BigDecimal.ZERO;
    }

    /** De lo devuelto, lo que el TPVV aun no ha completado. */
    public BigDecimal importeEnDevolucion() {
        return devoluciones.stream().filter(Devolucion::isPendiente).map(Devolucion::getImporte)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Lo devuelto de este pago (tambien lo que se esta tramitando): entero al cancelar o solo una parte. */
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

    public Reserva getReserva() {
        return reserva;
    }

    public String getFacturaTpvv() {
        return facturaTpvv;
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
