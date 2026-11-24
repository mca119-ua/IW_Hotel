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
│       └── db/migration/      migraciones Flyway (V1__esquema_inicial.sql, V2__..., ...)
├── frontend/             aplicación Angular
│   └── proxy.conf.json        /api → http://localhost:8080 en desarrollo
├── docs/                 especificación, diagramas (Mermaid) y mockups
├── docker-compose.yml    PostgreSQL + Adminer
└── README.md
```

## Requisitos previos

- **JDK 21** o superior (comprobar con `java -version`; `JAVA_HOME` debe apuntar a él).
- **Node.js 22** o superior con npm (comprobar con `node -v`).
- **Docker Desktop** (para la base de datos).
- Git.

No hace falta instalar Maven ni la CLI de Angular de forma global: se usan `./mvnw` y `npx ng` / `npm run`.

## Puesta en marcha

### 1. Base de datos

```bash
docker compose up -d
```

Levanta PostgreSQL en `localhost:5432` (BD `hotel`, usuario `hotel`, contraseña `hotel`) y Adminer en http://localhost:8081 para consultar la BD desde el navegador (sistema *PostgreSQL*, servidor `db`).

Para borrar todos los datos y empezar de cero: `docker compose down -v`.

### 2. Backend

```bash
cd backend
./mvnw spring-boot:run        # en Windows (cmd/PowerShell): mvnw.cmd spring-boot:run
```

Arranca en http://localhost:8080. Al iniciar, Flyway aplica las migraciones de `db/migration`.
La conexión se puede cambiar con las variables de entorno `DB_URL`, `DB_USER` y `DB_PASSWORD`.

### 3. Frontend

```bash
cd frontend
npm install                   # solo la primera vez
npm start
```

Abre http://localhost:4200.

## Base de datos y migraciones

El esquema lo crea **Flyway** al arrancar el backend, a partir de los scripts de `backend/src/main/resources/db/migration`.
`V1__esquema_inicial.sql` es el modelo de datos descrito en [docs/Diagramas.md](docs/Diagramas.md).

- Una migración ya aplicada **no se edita**: cualquier cambio del modelo va en un fichero nuevo (`V2__descripcion.sql`, `V3__...`).
- Si tu BD local se queda desfasada o con datos de prueba, bórrala y deja que Flyway la regenere: `docker compose down -v && docker compose up -d`.
- Si cambias el nombre o borras un fichero de migración, ejecuta `./mvnw clean` para que no quede la copia antigua en `target/`.

## Comprobación del entorno («hola mundo»)

| Qué | URL | Resultado esperado |
|---|---|---|
| Frontend + backend + BD | http://localhost:4200 | Página «Hotel Imperial» con el mensaje del backend, las versiones de Spring Boot y Java y la versión de PostgreSQL |
| Endpoint del backend | http://localhost:8080/api/hola | JSON con `mensaje`, `springBoot`, `java`, `baseDatos` |
| Estado del backend | http://localhost:8080/actuator/health | `"status": "UP"` (incluye la BD) |

El endpoint `/api/hola` ejecuta `SELECT version()` en PostgreSQL, así que si responde está comprobada toda la cadena: navegador → Angular → proxy → Spring Boot → PostgreSQL.

## Pruebas

```bash
cd backend  && ./mvnw test                     # no necesita la BD
cd frontend && npm test -- --watch=false
```

## Puertos

| Servicio | Puerto |
|---|---|
| Frontend (ng serve) | 4200 |
| Backend (Spring Boot) | 8080 |
| PostgreSQL | 5432 |
| Adminer | 8081 |

Si ya tenéis un PostgreSQL instalado en local escuchando en el 5432, paradlo o cambiad el puerto en `docker-compose.yml` (p. ej. `"5433:5432"`) y en `DB_URL`.
