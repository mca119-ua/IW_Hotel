package es.ua.iw.hotel.pagos;

import java.math.BigDecimal;
import java.util.Optional;

/** Sin credenciales ni simulador: la web solo ofrece el pago en el hotel. */
class TpvvNoConfigurado implements Tpvv {

    @Override
    public boolean disponible() {
        return false;
    }

    @Override
    public boolean simulado() {
        return false;
    }

    @Override
    public Cobro cobrar(String factura, BigDecimal importe, TarjetaPrueba tarjeta) {
        throw noDisponible();
    }

    @Override
    public Optional<Cobro> buscarCobro(String factura) {
        throw noDisponible();
    }

    @Override
    public String pedirDevolucion(String transaccion, BigDecimal importe, String motivo) {
        throw noDisponible();
    }

    @Override
    public boolean completarDevolucion(String solicitud) {
        throw noDisponible();
    }

    private static TpvvException noDisponible() {
        return new TpvvException("El pago con tarjeta no está disponible ahora. Puedes elegir el pago en el hotel.");
    }
}
