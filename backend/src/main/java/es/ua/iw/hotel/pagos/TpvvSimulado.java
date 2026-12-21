package es.ua.iw.hotel.pagos;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** TPVV de mentira para desarrollo: aprueba o rechaza al momento y guarda los cobros en memoria. */
class TpvvSimulado implements Tpvv {

    private final Map<String, Cobro> cobros = new ConcurrentHashMap<>();

    @Override
    public boolean disponible() {
        return true;
    }

    @Override
    public boolean simulado() {
        return true;
    }

    @Override
    public Cobro cobrar(String factura, BigDecimal importe, TarjetaPrueba tarjeta) {
        return cobros.computeIfAbsent(factura, f -> tarjeta == TarjetaPrueba.ACEPTADA
                ? new Cobro(true, "SIMULADO-" + UUID.randomUUID()) : new Cobro(false, null));
    }

    @Override
    public Optional<Cobro> buscarCobro(String factura) {
        return Optional.ofNullable(cobros.get(factura));
    }

    @Override
    public String pedirDevolucion(String transaccion, BigDecimal importe, String motivo) {
        return "SIMULADA-" + UUID.randomUUID();
    }

    @Override
    public boolean completarDevolucion(String solicitud) {
        return true;
    }
}
