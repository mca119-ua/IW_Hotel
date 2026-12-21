package es.ua.iw.hotel.config;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springframework.beans.factory.annotation.Value;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.core.util.Json;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import io.swagger.v3.oas.models.tags.Tag;

/**
 * Documentacion OpenAPI 3 de la API (springdoc), en dos grupos:
 * <ul>
 * <li><b>interoperacion</b>: solo las consultas publicas que necesitan otras aplicaciones
 * (catalogo y disponibilidad). Es la que se publica a los demas grupos.</li>
 * <li><b>completa</b>: todos los endpoints, incluido el mantenimiento del webmaster.</li>
 * </ul>
 * En local: Swagger UI en /swagger-ui.html y cada especificacion en /v3/api-docs/{grupo} (o .yaml).
 */
@Configuration
public class OpenApiConfig {

    public static final String CONTACTO_NOMBRE = "Mario Cano (grupo 4)";
    public static final String CONTACTO_EMAIL = "mca119@alu.ua.es";
    public static final String CONTACTO_TELEFONO = "+34 651 496 950";

    private static final String ESQUEMA_SEGURIDAD = "bearer";
    /** Operaciones de /auth que no requieren sesion: registro, activacion, recuperacion, inicio de sesion y enlaces. */
    private static final java.util.Set<String> RUTAS_AUTH_PUBLICAS = java.util.Set.of("/api/v1/auth/token",
            "/api/v1/auth/registro", "/api/v1/auth/activar", "/api/v1/auth/activacion/reenviar",
            "/api/v1/auth/activacion/estado", "/api/v1/auth/activacion/sesion",
            "/api/v1/auth/recuperar", "/api/v1/auth/nueva-contrasena",
            "/api/v1/auth/enlace", "/api/v1/auth/contrasena");
    private static final String ESQUEMA_ERROR = "ProblemDetail";

    /** Rutas de la documentacion de interoperacion; de ellas solo se publican los GET. */
    private static final String[] RUTAS_INTEROPERACION = {
            "/api/v1/disponibilidad/**",
            "/api/v1/tipos-habitacion/**",
            "/api/v1/habitaciones/**",
            "/api/v1/salas/**",
            "/api/v1/suplementos/**",
            "/api/v1/temporadas/**",
            "/api/v1/tarifas/**",
            "/api/v1/fotos/*/imagen" };

    /** Parametros solo utiles para el personal del hotel: no se muestran en la de interoperacion. */
    private static final Set<String> PARAMETROS_INTERNOS = Set.of("incluirInactivas", "incluirOcultas");

    private static final Pattern REFERENCIA_ESQUEMA = Pattern.compile("#/components/schemas/([\\w.-]+)");

    @Bean
    OpenAPI apiHotel(@Value("${hotel.api.url-publica:}") String urlPublica) {
        return new OpenAPI()
                .info(new Info()
                        .title("API del Hotel Imperial")
                        .version("v1")
                        .description("""
                                API REST del Hotel Imperial (Ingeniería Web, grupo 4).

                                * **Lectura pública**: catálogo (tipos de habitación, habitaciones, salas, \
                                suplementos, temporadas, tarifas, instalaciones y fotos) y búsqueda de \
                                disponibilidad con precio. No necesita token.
                                * **Escritura**: altas, cambios y bajas del catálogo, solo con un token de \
                                un usuario WEBMASTER. El token se obtiene con `POST /api/v1/auth/token` y se \
                                envía en la cabecera `Authorization: Bearer <token>`.
                                * **Errores**: siempre en formato `application/problem+json` (RFC 9457).
                                * **Fechas** en ISO 8601 (`2027-06-28`, `09:00`) y en la zona del hotel \
                                (Europe/Madrid). **Precios** en euros con IVA incluido.

                                Documentación completa con ejemplos: `docs/API.md` en el repositorio.""")
                        .contact(new Contact().name(CONTACTO_NOMBRE).email(CONTACTO_EMAIL)))
                .servers(servidores(urlPublica))
                .components(new Components()
                        .addSecuritySchemes(ESQUEMA_SEGURIDAD, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Token obtenido con POST /api/v1/auth/token")));
    }

    @Bean
    GroupedOpenApi grupoInteroperacion() {
        return GroupedOpenApi.builder()
                .group("interoperacion")
                .displayName("Interoperación (otros grupos)")
                .pathsToMatch(RUTAS_INTEROPERACION)
                .addOpenApiCustomizer(OpenApiConfig::soloConsultasPublicas)
                .build();
    }

    @Bean
    GroupedOpenApi grupoCompleto() {
        return GroupedOpenApi.builder()
                .group("completa")
                .displayName("Completa (equipo)")
                .pathsToMatch("/api/v1/**")
                .build();
    }

    /**
     * En todos los grupos: marca como protegidas las operaciones de escritura (y /auth/yo y las reservas), anade sus
     * respuestas 401/403 y pone el esquema de error a todas las respuestas 4xx.
     */
    @Bean
    GlobalOpenApiCustomizer seguridadYErrores() {
        return openApi -> {
            openApi.getComponents().addSchemas(ESQUEMA_ERROR, esquemaError());
            openApi.getPaths().forEach((ruta, item) -> item.readOperationsMap().forEach((metodo, op) -> {
                // Reservas y area de cliente: cualquier sesion (sin 403 de webmaster)
                boolean reservas = ruta.startsWith("/api/v1/reservas") || ruta.startsWith("/api/v1/mis-reservas")
                        || ruta.startsWith("/api/v1/perfil");
                boolean publica = RUTAS_AUTH_PUBLICAS.contains(ruta)
                        || (metodo == PathItem.HttpMethod.POST && ruta.equals("/api/v1/contacto"));
                boolean protegida = !publica && (ruta.equals("/api/v1/auth/yo") || reservas
                        || (metodo == PathItem.HttpMethod.GET && ruta.equals("/api/v1/contacto"))
                        || ruta.startsWith("/api/v1/informes")
                        || metodo != PathItem.HttpMethod.GET);
                if (protegida) {
                    op.addSecurityItem(new SecurityRequirement().addList(ESQUEMA_SEGURIDAD));
                    anadirRespuesta(op, "401", "Falta el token o no es válido");
                    if (!ruta.startsWith("/api/v1/auth") && !reservas) {
                        anadirRespuesta(op, "403", "El token no es de un usuario WEBMASTER");
                    }
                }
                if (metodo == PathItem.HttpMethod.POST || metodo == PathItem.HttpMethod.PUT) {
                    anadirRespuesta(op, "400", "Datos no válidos (ver «errores»)");
                }
                op.getResponses().forEach((codigo, respuesta) -> {
                    if (codigo.startsWith("4")) {
                        respuesta.setContent(new Content().addMediaType("application/problem+json",
                                new MediaType().schema(new Schema<>().$ref("#/components/schemas/" + ESQUEMA_ERROR))));
                    }
                });
            }));
        };
    }

    @SuppressWarnings("rawtypes")
    private static Schema esquemaError() {
        return new Schema<>()
                .type("object")
                .description("Error en formato RFC 9457 (application/problem+json).")
                .addProperty("type", new Schema<>().type("string").example("about:blank"))
                .addProperty("title", new Schema<>().type("string").example("Recurso no encontrado"))
                .addProperty("status", new Schema<>().type("integer").example(404))
                .addProperty("detail", new Schema<>().type("string").example("No se ha encontrado: Habitación 999."))
                .addProperty("errores", new Schema<>().type("array")
                        .description("Solo en los errores de validación (400): campo y mensaje.")
                        .items(new Schema<>().type("object")
                                .addProperty("campo", new Schema<>().type("string").example("numero"))
                                .addProperty("mensaje", new Schema<>().type("string").example("no debe ser nulo"))));
    }

    /** Deja solo las consultas (GET), sin parametros internos ni token, y con su propia descripcion. */
    private static void soloConsultasPublicas(OpenAPI openApi) {
        openApi.getPaths().values().forEach(item -> {
            item.setPost(null);
            item.setPut(null);
            item.setDelete(null);
            item.setPatch(null);
            if (item.getGet() != null && item.getGet().getParameters() != null) {
                item.getGet().getParameters().removeIf(p -> PARAMETROS_INTERNOS.contains(p.getName()));
            }
        });
        openApi.getPaths().entrySet().removeIf(e -> e.getValue().readOperations().isEmpty());
        openApi.getComponents().setSecuritySchemes(null);
        quitarEsquemasSinUsar(openApi);
        openApi.setTags(List.of(
                new Tag().name("Disponibilidad").description("Habitaciones y salas libres con su precio. Es la "
                        + "consulta principal: cada resultado trae lo necesario para mostrarlo."),
                new Tag().name("Tipos de habitación").description("Lo que se reserva: el número de habitación "
                        + "se asigna al reservar."),
                new Tag().name("Habitaciones").description("Habitaciones del hotel con sus tarifas y fotos."),
                new Tag().name("Salas").description("Salas de conferencias con aforo, equipamiento, servicios, "
                        + "tarifas y fotos."),
                new Tag().name("Suplementos").description("Régimen de las habitaciones y servicios de las salas, "
                        + "que se pagan aparte."),
                new Tag().name("Tarifas").description("Precio de cada tipo de habitación (por noche) y sala (por "
                        + "hora) en cada temporada."),
                new Tag().name("Temporadas").description("Temporadas baja, media y alta con sus periodos de fechas: "
                        + "cada noche u hora se cobra a la tarifa de su temporada."),
                new Tag().name("Fotos").description("Imágenes de las fotos que aparecen en el campo «fotos».")));
        openApi.info(new Info()
                .title("API del Hotel Imperial — interoperación")
                .version("v1")
                .contact(new Contact().name(CONTACTO_NOMBRE).email(CONTACTO_EMAIL))
                .description("""
                        Consultas públicas para que otras aplicaciones muestren el catálogo del Hotel Imperial \
                        y busquen habitaciones y salas libres con su precio.

                        * **Sin autenticación**: todas son `GET` y no necesitan token ni clave.
                        * **CORS abierto**: se pueden llamar desde el navegador de cualquier otra web.
                        * **Formato**: JSON UTF-8. Errores en `application/problem+json` (RFC 9457).
                        * **Fechas** en ISO 8601 (`2027-06-28`, `09:00`), en la zona del hotel (Europe/Madrid). \
                        **Precios** en euros con IVA incluido.

                        Instrucciones y ejemplos: `docs/API-interoperacion.md` en el repositorio.

                        **Contacto**: %s · %s · %s""".formatted(CONTACTO_NOMBRE, CONTACTO_EMAIL, CONTACTO_TELEFONO)));
    }

    /** Deja solo los esquemas a los que se llega desde las rutas (p. ej. quita los de las peticiones de escritura). */
    @SuppressWarnings("rawtypes")
    private static void quitarEsquemasSinUsar(OpenAPI openApi) {
        Map<String, Schema> esquemas = openApi.getComponents().getSchemas();
        if (esquemas == null) {
            return;
        }
        Set<String> usados = new HashSet<>();
        usados.add(ESQUEMA_ERROR); // lo referencian las respuestas de error, que se anaden despues
        Deque<String> pendientes = new ArrayDeque<>(referencias(Json.pretty(openApi.getPaths())));
        while (!pendientes.isEmpty()) {
            String nombre = pendientes.pop();
            if (usados.add(nombre) && esquemas.containsKey(nombre)) {
                pendientes.addAll(referencias(Json.pretty(esquemas.get(nombre))));
            }
        }
        esquemas.keySet().retainAll(usados);
    }

    private static List<String> referencias(String json) {
        return REFERENCIA_ESQUEMA.matcher(json).results().map(m -> m.group(1)).toList();
    }

    /** La API publicada (si se ha configurado su URL) y la local. */
    private static List<Server> servidores(String urlPublica) {
        Server local = new Server().url("http://localhost:8080").description("Desarrollo local");
        if (urlPublica == null || urlPublica.isBlank()) {
            return List.of(local);
        }
        return List.of(new Server().url(urlPublica.strip().replaceAll("/+$", "")).description("API publicada"), local);
    }

    private static void anadirRespuesta(Operation op, String codigo, String descripcion) {
        if (!op.getResponses().containsKey(codigo)) {
            op.getResponses().addApiResponse(codigo, new ApiResponse().description(descripcion));
        }
    }
}
