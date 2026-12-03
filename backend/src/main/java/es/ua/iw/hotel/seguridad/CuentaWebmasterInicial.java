package es.ua.iw.hotel.seguridad;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Crea (o actualiza) la cuenta del webmaster de la API desplegada a partir de las variables de entorno
 * HOTEL_WEBMASTER_EMAIL y HOTEL_WEBMASTER_PASSWORD. Asi la contrasena no esta en el codigo ni en la
 * documentacion. Si no se definen, no hace nada (en local se usan las cuentas de prueba).
 * Si la cuenta ya existe, se le vuelve a poner esa contrasena: para cambiarla basta con cambiar la variable.
 */
@Component
public class CuentaWebmasterInicial implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(CuentaWebmasterInicial.class);
    static final int LONGITUD_MINIMA = 12;

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;

    public CuentaWebmasterInicial(JdbcTemplate jdbc, PasswordEncoder passwordEncoder,
            @Value("${hotel.webmaster.email:}") String email, @Value("${hotel.webmaster.password:}") String password) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.email = email == null ? "" : email.strip();
        this.password = password == null ? "" : password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (email.isEmpty() && password.isEmpty()) {
            return;
        }
        if (email.isEmpty() || password.length() < LONGITUD_MINIMA) {
            throw new IllegalStateException("Para crear el webmaster hacen falta HOTEL_WEBMASTER_EMAIL y "
                    + "HOTEL_WEBMASTER_PASSWORD (al menos " + LONGITUD_MINIMA + " caracteres).");
        }
        String hash = passwordEncoder.encode(password);
        int actualizadas = jdbc.update("""
                UPDATE usuario SET password_hash = ?, rol = 'WEBMASTER', estado = 'ACTIVO', email_confirmado = TRUE
                 WHERE lower(email) = lower(?)
                """, hash, email);
        if (actualizadas == 0) {
            jdbc.update("""
                    INSERT INTO usuario (nombre, apellidos, email, rol, estado, email_confirmado, password_hash)
                    VALUES ('Webmaster', 'Hotel Imperial', ?, 'WEBMASTER', 'ACTIVO', TRUE, ?)
                    """, email, hash);
            LOG.info("Cuenta de webmaster creada: {}", email);
        } else {
            LOG.info("Cuenta de webmaster actualizada: {}", email);
        }
    }
}
