package es.ua.iw.hotel.seguridad;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import es.ua.iw.hotel.modelo.Rol;

/**
 * Autoridades de cada rol. El webmaster tiene tambien las de recepcion y cliente, y recepcion
 * las de cliente (RNF-02), asi que basta con comprobar el rol minimo necesario.
 */
public final class Roles {

    public static final String CLIENTE = "CLIENTE";
    public static final String RECEPCION = "RECEPCION";
    public static final String WEBMASTER = "WEBMASTER";

    private Roles() {
    }

    public static List<GrantedAuthority> autoridades(Rol rol) {
        List<String> roles = switch (rol) {
            case WEBMASTER -> List.of(WEBMASTER, RECEPCION, CLIENTE);
            case RECEPCION -> List.of(RECEPCION, CLIENTE);
            case CLIENTE -> List.of(CLIENTE);
        };
        return roles.stream().<GrantedAuthority>map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList();
    }

    /** Personal del hotel (recepcion o webmaster): puede ver los elementos inactivos u ocultos. */
    public static boolean esPersonal(Authentication auth) {
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> ("ROLE_" + RECEPCION).equals(a.getAuthority()));
    }
}
