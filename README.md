# Hotel Imperial — Ingeniería Web (Grupo 4)

Sitio web de un hotel: web escaparate, reservas de habitaciones y salas, área de cliente, panel de recepción y panel de webmaster.

## Tecnologías

| Capa | Tecnología | Versión |
|---|---|---|
| Base de datos | PostgreSQL (en Docker) | 17 |
| Backend | Java + Spring Boot (Web MVC, Data JPA, Validation, Flyway, Actuator) | Java 21 · Spring Boot 4.2 |
| Frontend | Angular (componentes standalone, signals, Vitest) | 22 |
| Construcción | Maven Wrapper (`mvnw`) · npm | — |

## Estructura del repositorio

```
IW_Hotel/
├── backend/              API REST con Spring Boot
│   ├── src/main/java/es/ua/iw/hotel/
│   └── src/main/resources/
│       ├── application.properties
│       ├── db/migration/      migraciones Flyway (V1__esquema_inicial.sql, V2__..., ...)
│       └── db/seed/           datos de prueba (R__datos_de_prueba.sql)
├── frontend/             aplicación Angular
│   ├── src/app/layout/        cabecera y pie del layout principal
│   ├── src/app/paginas/       una carpeta por página
│   └── proxy.conf.json        /api → http://localhost:8080 en desarrollo
├── docs/                 especificación, planificación, diagramas (Mermaid) y mockups
├── docker-compose.yml    PostgreSQL + Adminer
└── README.md
```

La planificación de la implementación está en [docs/Planificacion.md](docs/Planificacion.md).

## Requisitos previos

- **JDK 21** o superior (comprobar con `java -version`; `JAVA_HOME` debe apuntar a él).
- **Node.js 22** o superior con npm (comprobar con `node -v`).
- **Docker Desktop** (para la base de datos).
- Git.

No hace falta instalar Maven ni la CLI de Angular de forma global: se usan `./mvnw` y `npx ng` / `npm run`.

## Cómo arrancar la aplicación

Se arrancan tres cosas en este orden: base de datos, backend y frontend. Con **Docker Desktop abierto** y desde la raíz del repositorio. El backend y el frontend se quedan en ejecución, así que cada uno necesita su propia terminal (se paran con `Ctrl+C`).

### 1. Base de datos

```bash
docker compose up -d
```

Levanta PostgreSQL en `localhost:5432` (BD `hotel`, usuario `hotel`, contraseña `hotel`) y Adminer en http://localhost:8081 para consultar la BD desde el navegador (sistema *PostgreSQL*, servidor `db`).

Los contenedores vuelven a arrancar solos cada vez que se abre Docker Desktop, salvo que se hayan parado con `docker compose stop` o `docker compose down`. Para que además se abra al iniciar sesión en el equipo, activar en Docker Desktop *Settings → General → Start Docker Desktop when you sign in to your computer*.

Para borrar todos los datos y empezar de cero: `docker compose down -v`.

### 2. Backend (terminal 1)

```bash
cd backend
./mvnw spring-boot:run         # macOS y Linux
mvnw.cmd spring-boot:run     # Windows (PowerShell o cmd)

```

Arranca en http://localhost:8080. Al iniciar, Flyway aplica las migraciones de `db/migration`.
La conexión se puede cambiar con las variables de entorno `DB_URL`, `DB_USER` y `DB_PASSWORD`.

### 3. Frontend (terminal 2)

```bash
cd frontend
npm install                   # solo la primera vez
npm start
```

La aplicación queda en http://localhost:4200.

## Base de datos y migraciones

El esquema lo crea **Flyway** al arrancar el backend, a partir de los scripts de `backend/src/main/resources/db/migration`.
`V1__esquema_inicial.sql` es el modelo de datos descrito en [docs/Diagramas.md](docs/Diagramas.md).

- Una migración ya aplicada **no se edita**: cualquier cambio del modelo va en un fichero nuevo (`V2__descripcion.sql`, `V3__...`).
- Si tu BD local se queda desfasada o con datos de prueba, bórrala y deja que Flyway la regenere: `docker compose down -v` y después `docker compose up -d`.
- Si cambias el nombre o borras un fichero de migración, ejecuta `./mvnw clean` para que no quede la copia antigua en `target/`.

## Datos de prueba (seeds)

La primera vez que arranca el backend sobre una base de datos vacía se carga `db/seed/R__datos_de_prueba.sql`: usuarios, 40 habitaciones, 3 salas, temporadas, tarifas, suplementos, instalaciones, bloqueos, reservas y pagos, según los mockups. Las fechas de reservas y bloqueos son relativas al día de la carga.

Cuentas de prueba (contraseña de todas: `Imperial2026!`). En la web todavía no hay pantalla de inicio de sesión; con la API se obtiene un token (ver [API REST](#api-rest)).

| Rol | Correo |
|---|---|
| Webmaster | `elena.ortiz@hotelimperial.example` |
| Recepción | `maria.gil@hotelimperial.example` |
| Cliente | `lucia.martinez@example.com` |

- El seed solo carga datos si no hay usuarios. Para recargarlo (por ejemplo, tras cambiarlo o para actualizar las fechas): `docker compose down -v`, `docker compose up -d` y arrancar el backend.
- Para arrancar sin datos de prueba: variable de entorno `FLYWAY_LOCATIONS=classpath:db/migration`, sobre una base de datos nueva.

## Comprobación del entorno («hola mundo»)

| Qué | URL | Resultado esperado |
|---|---|---|
| Frontend + backend + BD | http://localhost:4200/estado | Página «Estado del sistema» con el mensaje del backend, las versiones de Spring Boot y Java y la versión de PostgreSQL |
| Endpoint del backend | http://localhost:8080/api/hola | JSON con `mensaje`, `springBoot`, `java`, `baseDatos` |
| Estado del backend | http://localhost:8080/actuator/health | `"status": "UP"` (incluye la BD) |

El endpoint `/api/hola` ejecuta `SELECT version()` en PostgreSQL, así que si responde está comprobada toda la cadena: navegador → Angular → proxy → Spring Boot → PostgreSQL.

## API REST

El backend expone una API REST en `/api/v1`: catálogo del hotel (habitaciones, salas, tarifas, temporadas, suplementos, instalaciones y fotos), búsqueda de disponibilidad con precio y mantenimiento del catálogo por el webmaster (con token JWT).

| Qué | Dónde |
|---|---|
| Guía de interoperación (para otros grupos) | [docs/API-interoperacion.md](docs/API-interoperacion.md) · [OpenAPI](docs/api/openapi-interoperacion.yaml) |
| Documentación completa de la API (equipo) | [docs/API.md](docs/API.md) · [OpenAPI](docs/api/openapi.yaml) |
| Swagger UI (con el backend arrancado) | http://localhost:8080/swagger-ui.html |

## Pruebas

Cada bloque se ejecuta desde la raíz del repositorio.

```bash
cd backend
mvnw.cmd test               
./mvnw test                 # macOS y Linux no necesita la BD
```

```bash
cd frontend
npm test -- --watch=false
```

## Puertos

| Servicio | Puerto |
|---|---|
| Frontend (ng serve) | 4200 |
| Backend (Spring Boot) | 8080 |
| PostgreSQL | 5432 |
| Adminer | 8081 |
