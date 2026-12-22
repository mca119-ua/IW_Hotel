package es.ua.iw.hotel.seguridad;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import es.ua.iw.hotel.modelo.Rol;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Seguridad de la API: sin sesion de servidor, autenticacion con token JWT (Bearer)
 * y autorizacion por rol (RNF-04).
 *
 * <ul>
 * <li>Lectura del catalogo, disponibilidad y documentacion: publicas (RF-12).</li>
 * <li>Altas, cambios y bajas del catalogo: solo WEBMASTER (RF-08).</li>
 * <li>Informes y usuarios: solo WEBMASTER (RF-09, RF-08).</li>
 * </ul>
 */
@Configuration
public class SeguridadConfig {

    @Bean
    SecurityFilterChain cadenaSeguridad(HttpSecurity http, JwtAuthenticationConverter conversor) throws Exception {
        http
                .csrf(csrf -> csrf.disable()) // sin cookies de sesion: CSRF no aplica a un token Bearer
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/v3/api-docs", "/v3/api-docs.yaml", "/v3/api-docs.yaml/**", "/v3/api-docs/**", "/swagger-ui/**",
                                "/swagger-ui.html").permitAll()
                        .requestMatchers("/actuator/health/**", "/actuator/info", "/api/hola", "/error").permitAll()
                        // Registro, activacion, recuperacion, inicio de sesion y enlaces del correo: sin sesion
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/token", "/api/v1/auth/registro",
                                "/api/v1/auth/activar", "/api/v1/auth/activacion/reenviar",
                                "/api/v1/auth/activacion/estado", "/api/v1/auth/activacion/sesion",
                                "/api/v1/auth/recuperar", "/api/v1/auth/nueva-contrasena",
                                "/api/v1/auth/enlace", "/api/v1/auth/contrasena").permitAll()
                        .requestMatchers("/api/v1/auth/**").authenticated()
                        // El formulario de contacto es publico; leer los mensajes, solo el webmaster (RF-30).
                        .requestMatchers(HttpMethod.POST, "/api/v1/contacto").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/contacto").hasRole(Roles.WEBMASTER)
                        // Informes: solo el webmaster. Antes de la regla que deja publicos los GET (RF-09)
                        .requestMatchers("/api/v1/informes", "/api/v1/informes/**").hasRole(Roles.WEBMASTER)
                        // Usuarios: datos personales, solo el webmaster. Tambien antes de la regla de los GET (RF-08)
                        .requestMatchers("/api/v1/usuarios", "/api/v1/usuarios/**").hasRole(Roles.WEBMASTER)
                        // Recepcion: reservas presenciales, bloqueos, panel del dia, clientes y cobros (RNF-02)
                        .requestMatchers("/api/v1/recepcion", "/api/v1/recepcion/**").hasRole(Roles.RECEPCION)
                        // Reservas: cualquier usuario con sesion (el webmaster y recepcion tambien son clientes, RNF-02)
                        .requestMatchers("/api/v1/reservas", "/api/v1/reservas/**", "/api/v1/mis-reservas",
                                "/api/v1/mis-reservas/**", "/api/v1/perfil", "/api/v1/perfil/**").hasRole(Roles.CLIENTE)
                        .requestMatchers(HttpMethod.GET, "/api/v1/**").permitAll()
                        .requestMatchers("/api/v1/**").hasRole(Roles.WEBMASTER)
                        .anyRequest().denyAll())
                .oauth2ResourceServer(rs -> rs
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(conversor))
                        .authenticationEntryPoint(SeguridadConfig::noAutenticado)
                        .accessDeniedHandler(SeguridadConfig::accesoDenegado))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(SeguridadConfig::noAutenticado)
                        .accessDeniedHandler(SeguridadConfig::accesoDenegado));
        return http.build();
    }

    private static void noAutenticado(HttpServletRequest req, HttpServletResponse res, Exception e)
            throws IOException {
        res.setHeader("WWW-Authenticate", "Bearer");
        escribirProblema(res, HttpStatus.UNAUTHORIZED, "No autenticado",
                "Falta el token de acceso, no es válido o su sesión se ha cerrado o ha caducado. "
                        + "Obtén uno con POST /api/v1/auth/token.");
    }

    private static void accesoDenegado(HttpServletRequest req, HttpServletResponse res, Exception e)
            throws IOException {
        escribirProblema(res, HttpStatus.FORBIDDEN, "Acceso denegado", "Tu rol no tiene permiso para esta operación.");
    }

    /** El claim "rol" del token se convierte en las autoridades de ese rol y de los inferiores. */
    @Bean
    JwtAuthenticationConverter conversorJwt() {
        JwtAuthenticationConverter conversor = new JwtAuthenticationConverter();
        conversor.setJwtGrantedAuthoritiesConverter(jwt -> {
            String rol = jwt.getClaimAsString("rol");
            if (rol == null) {
                return List.of();
            }
            try {
                return List.copyOf(Roles.autoridades(Rol.valueOf(rol)));
            } catch (IllegalArgumentException e) {
                return List.of();
            }
        });
        return conversor;
    }

    @Bean
    SecretKey claveJwt(@Value("${hotel.jwt.secreto}") String secreto) {
        byte[] bytes = secreto.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("hotel.jwt.secreto debe tener al menos 32 bytes (HS256)");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey clave) {
        return NimbusJwtEncoder.withSecretKey(clave).algorithm(MacAlgorithm.HS256).build();
    }

    /** Ademas de la firma, el emisor y la caducidad, cada token debe tener su sesion abierta (#9). */
    @Bean
    JwtDecoder jwtDecoder(SecretKey clave, SesionService sesiones) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(clave).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(TokenService.EMISOR), new SesionValidador(sesiones)));
        return decoder;
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * CORS abierto para la API: la pueden usar otras webs (otros grupos). Como la autenticacion
     * va en la cabecera Authorization y no en cookies, no se permiten credenciales.
     */
    @Bean
    CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOriginPatterns(List.of("*"));
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        cors.setExposedHeaders(List.of("Location", "Content-Disposition"));
        cors.setAllowCredentials(false);
        cors.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource fuente = new UrlBasedCorsConfigurationSource();
        fuente.registerCorsConfiguration("/api/**", cors);
        return fuente;
    }

    private static void escribirProblema(HttpServletResponse res, HttpStatus status, String titulo, String detalle)
            throws IOException {
        res.setStatus(status.value());
        res.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        res.setCharacterEncoding(StandardCharsets.UTF_8.name());
        res.getWriter().write("{\"type\":\"about:blank\",\"title\":\"" + titulo + "\",\"status\":" + status.value()
                + ",\"detail\":\"" + detalle + "\"}");
    }
}
