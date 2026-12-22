package es.ua.iw.hotel.catalogo;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import es.ua.iw.hotel.catalogo.dto.FotoDto;
import es.ua.iw.hotel.catalogo.dto.FotoPeticion;
import es.ua.iw.hotel.comun.ImagenNoValidaException;
import es.ua.iw.hotel.comun.RecursoNoEncontradoException;
import es.ua.iw.hotel.modelo.Espacio;
import es.ua.iw.hotel.modelo.Foto;
import es.ua.iw.hotel.modelo.FotoContenido;
import es.ua.iw.hotel.modelo.Instalacion;
import es.ua.iw.hotel.repositorio.EspacioRepository;
import es.ua.iw.hotel.repositorio.FotoContenidoRepository;
import es.ua.iw.hotel.repositorio.FotoRepository;
import es.ua.iw.hotel.repositorio.InstalacionRepository;

/**
 * Fotos de espacios (habitaciones y salas) e instalaciones (O-1). Se suben como fichero
 * (JPEG, PNG o WebP) y su contenido se guarda en la BD.
 */
@Service
@Transactional
public class FotoService {

    /** Imagen lista para servir. */
    public record Imagen(String tipoMime, byte[] datos) {
    }

    private final FotoRepository fotos;
    private final FotoContenidoRepository contenidos;
    private final EspacioRepository espacios;
    private final InstalacionRepository instalaciones;

    public FotoService(FotoRepository fotos, FotoContenidoRepository contenidos, EspacioRepository espacios,
            InstalacionRepository instalaciones) {
        this.fotos = fotos;
        this.contenidos = contenidos;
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

    public FotoDto subirAEspacio(Long espacioId, MultipartFile fichero, FotoPeticion datos) {
        espacio(espacioId);
        return subir(Foto.deEspacio(espacioId), fichero, datos);
    }

    public FotoDto subirAInstalacion(Long instalacionId, MultipartFile fichero, FotoPeticion datos) {
        instalacion(instalacionId);
        return subir(Foto.deInstalacion(instalacionId), fichero, datos);
    }

    /** Cambia el orden o si es la principal. La imagen no se cambia: se borra la foto y se sube otra. */
    public FotoDto actualizar(Long fotoId, FotoPeticion datos) {
        Foto f = buscar(fotoId);
        aplicar(f, datos);
        return FotoDto.de(f);
    }

    public void borrar(Long fotoId) {
        fotos.delete(buscar(fotoId)); // el contenido se borra en cascada en la BD
    }

    @Transactional(readOnly = true)
    public Imagen imagen(Long fotoId) {
        Foto f = buscar(fotoId);
        if (!f.isSubida()) {
            throw new RecursoNoEncontradoException("Imagen de la foto", fotoId);
        }
        FotoContenido c = contenidos.findById(fotoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Imagen de la foto", fotoId));
        return new Imagen(f.getTipoMime(), c.getDatos());
    }

    private FotoDto subir(Foto f, MultipartFile fichero, FotoPeticion datos) {
        byte[] bytes = leer(fichero);
        if (bytes.length == 0) {
            throw new ImagenNoValidaException("El fichero está vacío.");
        }
        TipoImagen tipo = TipoImagen.detectar(bytes).orElseThrow(() -> new ImagenNoValidaException(
                "El fichero no es una imagen admitida: sube una imagen JPEG, PNG o WebP."));
        f.marcarSubida(tipo.mime(), bytes.length);
        aplicar(f, datos);
        f = fotos.save(f);
        contenidos.save(new FotoContenido(f.getId(), bytes));
        return FotoDto.de(f);
    }

    private void aplicar(Foto f, FotoPeticion datos) {
        f.setOrden(datos.orden() == null ? 0 : datos.orden());
        f.setPrincipal(Boolean.TRUE.equals(datos.principal()));
        if (f.isPrincipal()) {
            quitarOtrasPrincipales(fotos.save(f));
        }
    }

    /** Solo puede haber una foto principal por espacio o instalacion. */
    private void quitarOtrasPrincipales(Foto principal) {
        List<Foto> hermanas = principal.getEspacioId() != null
                ? fotos.findByEspacioIdInOrderByOrdenAscIdAsc(List.of(principal.getEspacioId()))
                : fotos.findByInstalacionIdInOrderByOrdenAscIdAsc(List.of(principal.getInstalacionId()));
        hermanas.stream().filter(f -> !f.getId().equals(principal.getId())).forEach(f -> f.setPrincipal(false));
    }

    private static byte[] leer(MultipartFile fichero) {
        try {
            return fichero.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("No se ha podido leer el fichero subido", e);
        }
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
