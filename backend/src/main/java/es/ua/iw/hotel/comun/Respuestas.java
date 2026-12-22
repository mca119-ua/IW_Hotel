package es.ua.iw.hotel.comun;

import java.net.URI;

import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Ayudas para construir respuestas REST. */
public final class Respuestas {

    private Respuestas() {
    }

    /** 201 Created con la cabecera Location apuntando a la URL actual + "/{id}". */
    public static <T> ResponseEntity<T> creado(Object id, T cuerpo) {
        URI uri = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(id).toUri();
        return ResponseEntity.created(uri).body(cuerpo);
    }

    /** 201 Created con la cabecera Location en la ruta indicada (relativa a la raiz de la aplicacion). */
    public static <T> ResponseEntity<T> creadoEn(String ruta, Object id, T cuerpo) {
        URI uri = ServletUriComponentsBuilder.fromCurrentContextPath().path(ruta).buildAndExpand(id).toUri();
        return ResponseEntity.created(uri).body(cuerpo);
    }
}
