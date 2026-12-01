package es.ua.iw.hotel.config;

import java.util.List;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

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

/**
 * Documentacion OpenAPI 3 de la API (springdoc). En local:
 * Swagger UI en /swagger-ui.html y la especificacion en /v3/api-docs (JSON) o /v3/api-docs.yaml.
 */
@Configuration
public class OpenApiConfig {

    private static final String ESQUEMA_SEGURIDAD = "bearer";
    private static final String ESQUEMA_ERROR = "ProblemDetail";

    @Bean
    OpenAPI apiHotel() {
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
                        .contact(new Contact().name("Grupo 4 · Ingeniería Web")))
                .servers(List.of(new Server().url("http://localhost:8080").description("Desarrollo local")))
               .components(new Components()
                        .addSecuritySchemes(ESQUEMA_SEGURIDAD, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Token obtenido con POST /api/v1/auth/token"))
                        .addSchemas(ESQUEMA_ERROR, new Schema<>()
                                .type("object")
                                .description("Error en formato RFC 9457 (application/problem+json).")
                                .addProperty("type", new Schema<>().type("string").example("about:blank"))
                                .addProperty("title", new Schema<>().type("string").example("Recurso no encontrado"))
                                .addProperty("status", new Schema<>().type("integer").example(404))
                                .addProperty("detail", new Schema<>().type("string").example("Habitación 999 no encontrado"))
                                .addProperty("instance", new Schema<>().type("string").example("/api/v1/habitaciones/999"))
                                .addProperty("errores", new Schema<>().type("array")
                                        .description("Solo en los errores de validación (400): campo y mensaje.")
                                        .items(new Schema<>().type("object")
                                                .addProperty("campo", new Schema<>().type("string").example("numero"))
                                                .addProperty("mensaje", new Schema<>().type("string")
                                                        .example("no debe ser nulo"))))));
    }

    /**
     * Marca como protegidas las operaciones de escritura de /api/v1 (y /auth/yo), anade sus
     * respuestas 401/403 y pone el esquema de error a todas las respuestas 4xx.
     */
    @Bean
    OpenApiCustomizer seguridadYErrores() {
        return openApi -> openApi.getPaths().forEach((ruta, item) -> {
            if (!ruta.startsWith("/api/v1")) {
                return;
            }
            item.readOperationsMap().forEach((metodo, op) -> {
                boolean protegida = ruta.equals("/api/v1/auth/yo")
                        || (metodo != PathItem.HttpMethod.GET && !ruta.equals("/api/v1/auth/token"));
                if (protegida) {
                    op.addSecurityItem(new SecurityRequirement().addList(ESQUEMA_SEGURIDAD));
                    anadirRespuesta(op, "401", "Falta el token o no es válido");
                    if (!ruta.startsWith("/api/v1/auth")) {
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
            });
        });
    }

    private static void anadirRespuesta(Operation op, String codigo, String descripcion) {
        if (!op.getResponses().containsKey(codigo)) {
            op.getResponses().addApiResponse(codigo, new ApiResponse().description(descripcion));
        }
    }
}
