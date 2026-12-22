package es.ua.iw.hotel.pagos;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Tarjeta de prueba con la que se paga: el TPVV la acepta o la rechaza. No hay tarjetas reales.")
public enum TarjetaPrueba {
    ACEPTADA, RECHAZADA
}
