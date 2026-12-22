package es.ua.iw.hotel.modelo;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToIntFunction;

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

/**
 * Reserva de un unico espacio (habitacion o sala) entre dos instantes (RF-14). Guarda el precio
 * congelado al reservar (RF-27), su origen, quien la creo y cuando cambio por ultima vez (RF-26).
 */
@Entity
@Table(name = "reserva")
public class Reserva {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String localizador;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cliente_id")
    private Usuario cliente;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "creada_por")
    private Usuario creadaPor;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "espacio_id")
    private Espacio espacio;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "origen_reserva")
    private OrigenReserva origen;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "estado_reserva")
    private EstadoReserva estado;

    @Column(nullable = false)
    private Instant inicio;

    @Column(nullable = false)
    private Instant fin;

    @Column(name = "huespedes_o_asistentes", nullable = false)
    private int personas;

    /** Precio del espacio en todo el periodo (suma de cada noche u hora), congelado al reservar. */
    @Column(name = "precio_espacio", nullable = false, precision = 10, scale = 2)
    private BigDecimal precioEspacio;

    /** Espacio mas suplementos, IVA incluido. */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal total;

    @Column(name = "retenida_hasta")
    private Instant retenidaHasta;

    @Column(name = "creada_en", nullable = false)
    private Instant creadaEn;

    @Column(name = "modificada_en")
    private Instant modificadaEn;

    @Column(name = "cancelada_en")
    private Instant canceladaEn;

    @Column(name = "motivo_cancelacion", length = 300)
    private String motivoCancelacion;

    @OneToMany(mappedBy = "reserva", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<ReservaSuplemento> suplementos = new ArrayList<>();

    @OneToMany(mappedBy = "reserva", cascade = CascadeType.ALL)
    @OrderBy("id")
    private List<Pago> pagos = new ArrayList<>();

    protected Reserva() {
    }

    public Reserva(String localizador, Usuario cliente, Usuario creadaPor, Espacio espacio, OrigenReserva origen,
            Instant inicio, Instant fin, int personas, BigDecimal precioEspacio, Instant creadaEn) {
        this.localizador = localizador;
        this.cliente = cliente;
        this.creadaPor = creadaPor;
        this.espacio = espacio;
        this.origen = origen;
        this.estado = EstadoReserva.CONFIRMADA;
        this.inicio = inicio;
        this.fin = fin;
        this.personas = personas;
        this.precioEspacio = precioEspacio;
        this.total = precioEspacio;
        this.creadaEn = creadaEn;
    }

    /** Anade un suplemento con su precio actual, que queda congelado (RF-27), y lo suma al total. */
    public ReservaSuplemento anadirSuplemento(Suplemento suplemento, int cantidad) {
        ReservaSuplemento linea = new ReservaSuplemento(this, suplemento, cantidad, suplemento.getPrecio());
        suplementos.add(linea);
        total = total.add(linea.getImporte());
        return linea;
    }

    public Pago anadirPago(MetodoPago metodo, Instant fecha) {
        Pago pago = new Pago(this, metodo, total, fecha);
        pagos.add(pago);
        return pago;
    }

    /** Retiene el espacio mientras el cliente paga con tarjeta (RF-15). */
    public Pago retenerParaPago(Instant ahora, Instant hasta) {
        estado = EstadoReserva.PENDIENTE_PAGO;
        retenidaHasta = hasta;
        Pago pago = Pago.conTarjeta(this, total, ahora, hasta);
        pagos.add(pago);
        return pago;
    }

    /** El pago con tarjeta se ha aprobado: la reserva deja de estar retenida y queda en firme. */
    public void confirmar() {
        estado = EstadoReserva.CONFIRMADA;
        retenidaHasta = null;
    }

    /** Lo que el TPVV esta devolviendo todavia. */
    public BigDecimal importeEnDevolucion() {
        return pagos.stream().map(Pago::importeEnDevolucion).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Total cobrado en pagos con estado PAGADO, sin lo que ya se ha devuelto. */
    public BigDecimal importePagado() {
        return pagos.stream().map(Pago::importeCobrado).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Total devuelto, por cambios de fechas o por la cancelacion. */
    public BigDecimal importeDevuelto() {
        return pagos.stream().map(Pago::importeDevuelto).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** El pago que resume como esta la reserva: el pendiente si lo hay y, si no, el ultimo que siga en pie. */
    public Pago pagoActual() {
        Pago actual = null;
        for (Pago p : pagos) {
            if (p.getEstado() == EstadoPago.PENDIENTE) {
                return p;
            }
            if (actual == null || p.getEstado() != EstadoPago.CANCELADO) {
                actual = p;
            }
        }
        return actual;
    }

    /** Importe pendiente de cobro (0 si la reserva esta cancelada o ya pagada). */
    public BigDecimal importePendiente() {
        if (estado == EstadoReserva.CANCELADA) {
            return BigDecimal.ZERO;
        }
        BigDecimal pendiente = total.subtract(importePagado());
        return pendiente.signum() > 0 ? pendiente : BigDecimal.ZERO;
    }

    /**
     * Registra un cobro en el hotel (CU-22, RF-37). Si cubre todo lo pendiente y existe un pago
     * EN_HOTEL pendiente, lo marca como PAGADO; si es parcial, reduce el pendiente y crea el pago cobrado.
     */
    public Pago registrarCobroEnHotel(BigDecimal importe, Instant ahora) {
        BigDecimal pendiente = importePendiente();
        Pago pagoPendiente = pagos.stream()
                .filter(p -> p.getEstado() == EstadoPago.PENDIENTE && p.getMetodo() == MetodoPago.EN_HOTEL)
                .findFirst()
                .orElse(null);
        if (pagoPendiente != null && importe.compareTo(pendiente) == 0) {
            pagoPendiente.ajustarImportePendiente(importe);
            pagoPendiente.marcarPagado(ahora);
            return pagoPendiente;
        }
        if (pagoPendiente != null) {
            pagoPendiente.ajustarImportePendiente(pendiente.subtract(importe));
        }
        Pago cobro = Pago.cobrado(this, MetodoPago.EN_HOTEL, importe, ahora);
        pagos.add(cobro);
        return cobro;
    }

    /** Cancela la reserva y libera el espacio (la restriccion de solapes solo mira las activas). */
    public void cancelar(Instant ahora) {
        cancelar(ahora, null);
    }

    /** Cancela con un motivo opcional del cliente (CU-15). */
    public void cancelar(Instant ahora, String motivo) {
        estado = EstadoReserva.CANCELADA;
        retenidaHasta = null;
        canceladaEn = ahora;
        modificadaEn = ahora;
        motivoCancelacion = motivo;
    }

    /**
     * Cambia las fechas (y, en una habitacion, puede cambiar la habitacion asignada) con el precio del
     * espacio recalculado. Los suplementos conservan su precio congelado y solo cambia la cantidad
     * (noches, personas u horas). Lo pendiente de pagar pasa a ser el total nuevo (CU-15).
     */
    public void cambiarPeriodo(Espacio espacio, Instant inicio, Instant fin, BigDecimal precioEspacio,
            ToIntFunction<Suplemento> cantidad, Instant ahora) {
        this.espacio = espacio;
        this.inicio = inicio;
        this.fin = fin;
        this.precioEspacio = precioEspacio;
        BigDecimal nuevoTotal = precioEspacio;
        for (ReservaSuplemento linea : suplementos) {
            linea.setCantidad(cantidad.applyAsInt(linea.getSuplemento()));
            nuevoTotal = nuevoTotal.add(linea.getImporte());
        }
        this.total = nuevoTotal;
        this.modificadaEn = ahora;
        ajustarPagos(ahora);
    }

    /**
     * Cuadra los pagos con el total nuevo (CU-15, RF-25). Si falta dinero, queda pendiente solo la diferencia;
     * si sobra, se devuelve por el mismo metodo empezando por el cobro mas reciente.
     */
    private void ajustarPagos(Instant ahora) {
        BigDecimal falta = total.subtract(importePagado());
        List<Pago> pendientes = pagos.stream().filter(p -> p.getEstado() == EstadoPago.PENDIENTE).toList();
        if (falta.signum() > 0) {
            if (pendientes.isEmpty()) {
                pagos.add(new Pago(this, MetodoPago.EN_HOTEL, falta, ahora));
            } else {
                pendientes.getFirst().ajustarImportePendiente(falta);
            }
            return;
        }
        pendientes.forEach(p -> p.anularPorCancelacion(ahora));
        BigDecimal sobra = falta.negate();
        for (Pago p : pagos.reversed().stream().sorted(Comparator.comparing(Pago::getFecha).reversed()).toList()) {
            sobra = sobra.subtract(p.devolverHasta(sobra, ahora));
        }
    }

    public Long getId() {
        return id;
    }

    public String getLocalizador() {
        return localizador;
    }

    public Usuario getCliente() {
        return cliente;
    }

    public Usuario getCreadaPor() {
        return creadaPor;
    }

    public Espacio getEspacio() {
        return espacio;
    }

    public OrigenReserva getOrigen() {
        return origen;
    }

    public EstadoReserva getEstado() {
        return estado;
    }

    public Instant getInicio() {
        return inicio;
    }

    public Instant getFin() {
        return fin;
    }

    public int getPersonas() {
        return personas;
    }

    public BigDecimal getPrecioEspacio() {
        return precioEspacio;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public Instant getRetenidaHasta() {
        return retenidaHasta;
    }

    public Instant getCreadaEn() {
        return creadaEn;
    }

    public Instant getModificadaEn() {
        return modificadaEn;
    }

    public Instant getCanceladaEn() {
        return canceladaEn;
    }

    public String getMotivoCancelacion() {
        return motivoCancelacion;
    }

    public List<ReservaSuplemento> getSuplementos() {
        return suplementos;
    }

    public List<Pago> getPagos() {
        return pagos;
    }
}
