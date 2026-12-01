package es.ua.iw.hotel.catalogo;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.ua.iw.hotel.catalogo.dto.FotoDto;
import es.ua.iw.hotel.catalogo.dto.FotoPeticion;
import es.ua.iw.hotel.comun.RecursoNoEncontradoException;
import es.ua.iw.hotel.modelo.Espacio;
import es.ua.iw.hotel.modelo.Foto;
import es.ua.iw.hotel.modelo.Instalacion;
import es.ua.iw.hotel.repositorio.EspacioRepository;
import es.ua.iw.hotel.repositorio.FotoRepository;
import es.ua.iw.hotel.repositorio.InstalacionRepository;

/** Fotos de espacios (habitaciones y salas) e instalaciones (O-1). Solo se guarda la URL. */
@Service
@Transactional
public class FotoService {

    private final FotoRepository fotos;
    private final EspacioRepository espacios;
    private final InstalacionRepository instalaciones;

    public FotoService(FotoRepository fotos, EspacioRepository espacios, InstalacionRepository instalaciones) {
        this.fotos = fotos;
        this.espacios = espacios;
        this.instalaciones = instalaciones;
    }

    @Transactional(readOnly = true)
    public List<FotoDto> deEspacio(Long espacioId, boolean verInactivos) {
        Espacio e = espacio(espacioId);
        if (!e.isActivo() && !verInactivos) {
            throw new RecursoNoEncontradoException("Espacio", espacioId);
        }
        return fotos.findByEspacioIdInOrderByOrdenAscIdAsc(List.of(espacioId)).stream().map(FotoDto::de).toList();
    }

    @Transactional(readOnly = true)
    public List<FotoDto> deInstalacion(Long instalacionId, boolean verOcultas) {
        Instalacion i = instalacion(instalacionId);
        if (!i.isActiva() && !verOcultas) {
            throw new RecursoNoEncontradoException("Instalación", instalacionId);
        }
        return fotos.findByInstalacionIdInOrderByOrdenAscIdAsc(List.of(instalacionId)).stream().map(FotoDto::de)
                .toList();
    }

    public FotoDto agregarAEspacio(Long espacioId, FotoPeticion p) {
        espacio(espacioId);
        return guardar(Foto.deEspacio(espacioId), p);
    }

    public FotoDto agregarAInstalacion(Long instalacionId, FotoPeticion p) {
        instalacion(instalacionId);
        return guardar(Foto.deInstalacion(instalacionId), p);
    }

    public FotoDto actualizar(Long fotoId, FotoPeticion p) {
        return guardar(buscar(fotoId), p);
    }

    public void borrar(Long fotoId) {
        fotos.delete(buscar(fotoId));
    }

    private FotoDto guardar(Foto f, FotoPeticion p) {
        f.setUrl(p.url().trim());
        f.setOrden(p.orden() == null ? 0 : p.orden());
        f.setPrincipal(Boolean.TRUE.equals(p.principal()));
        f = fotos.save(f);
        if (f.isPrincipal()) {
            quitarOtrasPrincipales(f);
        }
        return FotoDto.de(f);
    }

    /** Solo puede haber una foto principal por espacio o instalacion. */
    private void quitarOtrasPrincipales(Foto principal) {
        List<Foto> hermanas = principal.getEspacioId() != null
                ? fotos.findByEspacioIdInOrderByOrdenAscIdAsc(List.of(principal.getEspacioId()))
                : fotos.findByInstalacionIdInOrderByOrdenAscIdAsc(List.of(principal.getInstalacionId()));
        hermanas.stream().filter(f -> !f.getId().equals(principal.getId())).forEach(f -> f.setPrincipal(false));
    }

    private Foto buscar(Long id) {
        return fotos.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Foto", id));
    }

    private Espacio espacio(Long id) {
        return espacios.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Espacio", id));
    }

    private Instalacion instalacion(Long id) {
        return instalaciones.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Instalación", id));
    }
}
