package es.ua.iw.hotel.seguridad;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Rechaza los tokens cuya sesion esta cerrada, ha caducado o pertenece a una cuenta que ya no esta
 * activa. Se aplica en cada peticion autenticada; el resultado es un 401.
 */
public class SesionValidador implements OAuth2TokenValidator<Jwt> {

    public static final String CLAIM_SESION = "sid";
    private static final OAuth2Error SESION_NO_VALIDA = new OAuth2Error("invalid_token",
            "La sesión se ha cerrado o ha caducado.", null);

    private final SesionService sesiones;

    public SesionValidador(SesionService sesiones) {
        this.sesiones = sesiones;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        return sesiones.validar(jwt.getClaimAsString(CLAIM_SESION))
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(SESION_NO_VALIDA);
    }
}
