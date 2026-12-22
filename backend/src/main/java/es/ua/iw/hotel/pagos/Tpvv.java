package es.ua.iw.hotel.pagos;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Pasarela de pago con tarjeta (RF-23). El hotel nunca maneja datos de tarjeta: solo elige que tarjeta de
 * prueba se usa. Todas las operaciones fallan con {@link TpvvException} si la pasarela no responde.
 */
public interface Tpvv {

    /** Si se puede pagar con tarjeta. */
    boolean disponible();

    /** Si es un simulador que no sale de esta aplicacion. */
    boolean simulado();

    /**
     * Cobra el importe. La factura identifica el intento y no se puede repetir: si ya se uso, devuelve el
     * resultado de aquel cobro en lugar de cobrar otra vez.
     */
    Cobro cobrar(String factura, BigDecimal importe, TarjetaPrueba tarjeta);

    /** El cobro hecho con esa factura, si lo hay. */
    Optional<Cobro> buscarCobro(String factura);

    /** Pide devolver parte de un cobro y da el identificador de la solicitud. Si ya habia una igual, da esa. */
    String pedirDevolucion(String transaccion, BigDecimal importe, String motivo);

    /** Completa una solicitud (repetible sin efecto). Devuelve false si se rechazo y hay que pedirla de nuevo. */
    boolean completarDevolucion(String solicitud);

    record Cobro(boolean aprobado, String transaccion) {
    }
}
