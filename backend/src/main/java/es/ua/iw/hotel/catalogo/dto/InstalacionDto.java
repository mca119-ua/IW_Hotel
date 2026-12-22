package es.ua.iw.hotel.catalogo.dto;

import java.util.List;

import es.ua.iw.hotel.modelo.AccesoInstalacion;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Instalación del escaparate (RF-29).")
public record InstalacionDto(
        @Schema(example = "2") Long id,
        @Schema(example = "Restaurante Imperial") String nombre,
        @Schema(example = "Desayuno buffet para clientes alojados; carta y menús abiertos al público.")
        String descripcion,
        @Schema(example = "Todos los días 7:30 – 23:00") String horario,
        @Schema(description = "A quién va dirigida.") AccesoInstalacion acceso,
        @Schema(description = "Posición en el escaparate.", example = "2") int orden,
        @Schema(description = "Si es false, está oculta en la web.") boolean activa,
        List<FotoDto> fotos) {
}
