package es.ua.iw.hotel.modelo;

import java.math.BigDecimal;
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

/**
 * Parte de un pago que se devuelve por el mismo metodo cuando un cambio de fechas abarata la reserva
 * (CU-15, RF-25). Las cancelaciones no la usan: el pago entero pasa a REEMBOLSADO.
 */
@Entity
@Table(name = "devolucion")
public class Devolucion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pago_id")
    private Pago pago;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal importe;

    @Column(nullable = false)
    private Instant fecha;

    protected Devolucion() {
    }

    Devolucion(Pago pago, BigDecimal importe, Instant fecha) {
        this.pago = pago;
        this.importe = importe;
        this.fecha = fecha;
    }

    public Long getId() {
        return id;
    }

    public Pago getPago() {
        return pago;
    }

    public BigDecimal getImporte() {
        return importe;
    }

    public Instant getFecha() {
        return fecha;
    }
}
