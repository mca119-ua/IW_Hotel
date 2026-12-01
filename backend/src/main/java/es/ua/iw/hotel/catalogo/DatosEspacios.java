package es.ua.iw.hotel.catalogo;

import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import es.ua.iw.hotel.catalogo.dto.FotoDto;
import es.ua.iw.hotel.catalogo.dto.TarifasDto;
import es.ua.iw.hotel.modelo.Foto;
import es.ua.iw.hotel.modelo.NivelTemporada;
import es.ua.iw.hotel.modelo.Tarifa;
import es.ua.iw.hotel.repositorio.FotoRepository;
import es.ua.iw.hotel.repositorio.TarifaRepository;

/** Tarifas y fotos de varios espacios o instalaciones a la vez, para no hacer una consulta por elemento. */
@Component
public class DatosEspacios {

    private final TarifaRepository tarifas;
    private final FotoRepository fotos;

    public DatosEspacios(TarifaRepository tarifas, FotoRepository fotos) {
        this.tarifas = tarifas;
        this.fotos = fotos;
    }

    public Map<Long, TarifasDto> tarifas(Collection<Long> espacioIds) {
        if (espacioIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Map<NivelTemporada, Tarifa>> porEspacio = new HashMap<>();
        for (Tarifa t : tarifas.findByEspacioIdIn(espacioIds)) {
            porEspacio.computeIfAbsent(t.getEspacioId(), k -> new EnumMap<>(NivelTemporada.class)).put(t.getNivel(), t);
        }
        Map<Long, TarifasDto> resultado = new HashMap<>();
        porEspacio.forEach((id, niveles) -> resultado.put(id, aDto(niveles)));
        return resultado;
    }

    public Map<Long, List<FotoDto>> fotosDeEspacios(Collection<Long> espacioIds) {
        if (espacioIds.isEmpty()) {
            return Map.of();
        }
        return fotos.findByEspacioIdInOrderByOrdenAscIdAsc(espacioIds).stream()
                .collect(Collectors.groupingBy(Foto::getEspacioId, Collectors.mapping(FotoDto::de, Collectors.toList())));
    }

    public Map<Long, List<FotoDto>> fotosDeInstalaciones(Collection<Long> instalacionIds) {
        if (instalacionIds.isEmpty()) {
            return Map.of();
        }
        return fotos.findByInstalacionIdInOrderByOrdenAscIdAsc(instalacionIds).stream()
                .collect(Collectors.groupingBy(Foto::getInstalacionId,
                        Collectors.mapping(FotoDto::de, Collectors.toList())));
    }

    /** Crea o actualiza las tres tarifas del espacio. Las reservas ya hechas no cambian (RF-27). */
    public TarifasDto guardarTarifas(Long espacioId, TarifasDto nuevas) {
        Map<NivelTemporada, Tarifa> actuales = new EnumMap<>(NivelTemporada.class);
        tarifas.findByEspacioId(espacioId).forEach(t -> actuales.put(t.getNivel(), t));
        guardar(actuales, espacioId, NivelTemporada.BAJA, nuevas);
        guardar(actuales, espacioId, NivelTemporada.MEDIA, nuevas);
        guardar(actuales, espacioId, NivelTemporada.ALTA, nuevas);
        return aDto(actuales);
    }

    private void guardar(Map<NivelTemporada, Tarifa> actuales, Long espacioId, NivelTemporada nivel, TarifasDto nuevas) {
        var precio = switch (nivel) {
            case BAJA -> nuevas.baja();
            case MEDIA -> nuevas.media();
            case ALTA -> nuevas.alta();
        };
        precio = precio.setScale(2, java.math.RoundingMode.HALF_UP);
        Tarifa t = actuales.get(nivel);
        if (t == null) {
            t = new Tarifa(espacioId, nivel, precio);
        } else {
            t.setPrecio(precio);
        }
        actuales.put(nivel, tarifas.save(t));
    }

    private static TarifasDto aDto(Map<NivelTemporada, Tarifa> niveles) {
        return new TarifasDto(precio(niveles, NivelTemporada.BAJA), precio(niveles, NivelTemporada.MEDIA),
                precio(niveles, NivelTemporada.ALTA));
    }

    private static java.math.BigDecimal precio(Map<NivelTemporada, Tarifa> niveles, NivelTemporada nivel) {
        Tarifa t = niveles.get(nivel);
        return t == null ? null : t.getPrecio();
    }
}
