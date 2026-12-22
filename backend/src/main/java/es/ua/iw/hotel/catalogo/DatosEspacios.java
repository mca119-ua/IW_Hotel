package es.ua.iw.hotel.catalogo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import es.ua.iw.hotel.catalogo.dto.FotoDto;
import es.ua.iw.hotel.catalogo.dto.TarifasDto;
import es.ua.iw.hotel.modelo.Foto;
import es.ua.iw.hotel.modelo.NivelTemporada;
import es.ua.iw.hotel.modelo.Tarifa;
import es.ua.iw.hotel.modelo.Temporada;
import es.ua.iw.hotel.repositorio.FotoRepository;
import es.ua.iw.hotel.repositorio.TarifaRepository;
import es.ua.iw.hotel.repositorio.TemporadaRepository;

/**
 * Tarifas y fotos de varios elementos a la vez, para no hacer una consulta por elemento.
 * Las tarifas son por tipo de habitacion (por noche) o por sala (por hora), y temporada.
 */
@Component
public class DatosEspacios {

    private final TarifaRepository tarifas;
    private final TemporadaRepository temporadas;
    private final FotoRepository fotos;

    public DatosEspacios(TarifaRepository tarifas, TemporadaRepository temporadas, FotoRepository fotos) {
        this.tarifas = tarifas;
        this.temporadas = temporadas;
        this.fotos = fotos;
    }

    /** Precio de cada temporada por tipo de habitacion. */
    public Map<Long, Map<NivelTemporada, BigDecimal>> preciosDeTipos(Collection<Long> tipoIds) {
        return tipoIds.isEmpty() ? Map.of()
                : porNivel(tarifas.findByTipoHabitacionIdIn(tipoIds), Tarifa::getTipoHabitacionId);
    }

    /** Precio de cada temporada por sala. */
    public Map<Long, Map<NivelTemporada, BigDecimal>> preciosDeSalas(Collection<Long> salaIds) {
        return salaIds.isEmpty() ? Map.of() : porNivel(tarifas.findBySalaIdIn(salaIds), Tarifa::getSalaId);
    }

    public Map<Long, TarifasDto> tarifasDeTipos(Collection<Long> tipoIds) {
        return aDtos(preciosDeTipos(tipoIds));
    }

    public Map<Long, TarifasDto> tarifasDeSalas(Collection<Long> salaIds) {
        return aDtos(preciosDeSalas(salaIds));
    }

    /** Crea o actualiza las tres tarifas de un tipo de habitacion. Las reservas hechas no cambian (RF-27). */
    public TarifasDto guardarTarifasDeTipo(Long tipoId, TarifasDto nuevas) {
        List<Tarifa> actuales = tarifas.findByTipoHabitacionIdIn(List.of(tipoId));
        return guardar(actuales, nuevas, (temporada, precio) -> Tarifa.deTipoHabitacion(tipoId, temporada, precio));
    }

    /** Crea o actualiza las tres tarifas de una sala. Las reservas hechas no cambian (RF-27). */
    public TarifasDto guardarTarifasDeSala(Long salaId, TarifasDto nuevas) {
        List<Tarifa> actuales = tarifas.findBySalaIdIn(List.of(salaId));
        return guardar(actuales, nuevas, (temporada, precio) -> Tarifa.deSala(salaId, temporada, precio));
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

    private interface NuevaTarifa {
        Tarifa crear(Temporada temporada, BigDecimal precio);
    }

    private TarifasDto guardar(List<Tarifa> actuales, TarifasDto nuevas, NuevaTarifa nueva) {
        Map<NivelTemporada, Tarifa> porNivel = new EnumMap<>(NivelTemporada.class);
        actuales.forEach(t -> porNivel.put(t.getNivel(), t));
        for (Temporada temporada : temporadas.findAllByOrderByIdAsc()) {
            BigDecimal precio = precio(nuevas, temporada.getNivel()).setScale(2, RoundingMode.HALF_UP);
            Tarifa t = porNivel.get(temporada.getNivel());
            if (t == null) {
                t = nueva.crear(temporada, precio);
            } else {
                t.setPrecio(precio);
            }
            porNivel.put(temporada.getNivel(), tarifas.save(t));
        }
        Map<NivelTemporada, BigDecimal> precios = new EnumMap<>(NivelTemporada.class);
        porNivel.forEach((nivel, t) -> precios.put(nivel, t.getPrecio()));
        return aDto(precios);
    }

    private static Map<Long, Map<NivelTemporada, BigDecimal>> porNivel(List<Tarifa> lista, Function<Tarifa, Long> clave) {
        Map<Long, Map<NivelTemporada, BigDecimal>> resultado = new HashMap<>();
        for (Tarifa t : lista) {
            resultado.computeIfAbsent(clave.apply(t), k -> new EnumMap<>(NivelTemporada.class))
                    .put(t.getNivel(), t.getPrecio());
        }
        return resultado;
    }

    private static Map<Long, TarifasDto> aDtos(Map<Long, Map<NivelTemporada, BigDecimal>> precios) {
        Map<Long, TarifasDto> resultado = new HashMap<>();
        precios.forEach((id, niveles) -> resultado.put(id, aDto(niveles)));
        return resultado;
    }

    private static TarifasDto aDto(Map<NivelTemporada, BigDecimal> niveles) {
        return new TarifasDto(niveles.get(NivelTemporada.BAJA), niveles.get(NivelTemporada.MEDIA),
                niveles.get(NivelTemporada.ALTA));
    }

    private static BigDecimal precio(TarifasDto t, NivelTemporada nivel) {
        return switch (nivel) {
            case BAJA -> t.baja();
            case MEDIA -> t.media();
            case ALTA -> t.alta();
        };
    }
}
