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
│       ├── db/catalogo/       catálogo de prueba (también en la API desplegada)
│       └── db/seed/           cuentas, bloqueos y reservas de prueba (solo en local)
│   ├── Dockerfile             imagen de la API para el despliegue
│   └── arranque.sh            arranque de la imagen (convierte DATABASE_URL a JDBC si hace falta)
├── frontend/             aplicación Angular
│   ├── src/app/layout/        cabecera y pie del layout principal
│   ├── src/app/paginas/       una carpeta por página
│   └── proxy.conf.json        /api → http://localhost:8080 en desarrollo
├── docs/                 especificación, planificación, diagramas (Mermaid) y mockups
├── docker-compose.yml    PostgreSQL + Adminer + Mailpit
├── render.yaml           despliegue de la API en Render (Blueprint)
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

Levanta PostgreSQL en `localhost:5432` (BD `hotel`, usuario `hotel`, contraseña `hotel`), Adminer en http://localhost:8081 para consultar la BD desde el navegador (sistema *PostgreSQL*, servidor `db`) y **Mailpit** en http://localhost:8025 para ver los correos que envía el backend sin mandarlos de verdad (SMTP en el puerto 1025).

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

## Correo en desarrollo (Mailpit)

Los correos de activación de cuenta y recuperación de contraseña se envían por SMTP a **Mailpit**, que se levanta con `docker compose up -d`:

- **Bandeja web**: http://localhost:8025 (aquí aparecen los correos de prueba).
- **SMTP**: `localhost:1025`.

No hace falta configurar nada: el backend apunta a Mailpit por defecto (`spring.mail.host=localhost`, `spring.mail.port=1025` en `application.properties`). La URL que se usa para construir los enlaces de los correos es `http://localhost:4200` y se puede cambiar con `HOTEL_WEB_URL`.

En la API desplegada (Render, perfil `prod`) no hay servidor SMTP: el correo se escribe en el log del servicio en lugar de enviarse, de forma que el registro y la recuperación siguen funcionando.

## Pago con tarjeta (TPVV)

El pago con tarjeta usa el TPVV virtual de otro grupo, [Pasa la Pasta](https://pasalapasta.spaincentral.cloudapp.azure.com/docs.html). No hay tarjetas ni dinero reales.

- **Sin configurar nada**, en local se usa un TPVV simulado que no sale de la aplicación.
- **Con el TPVV de verdad**, hay que definir estas variables de entorno antes de arrancar el backend. Las credenciales las tiene el equipo y **no se guardan en el repositorio**.

| Variable | Valor |
|---|---|
| `HOTEL_TPVV_USUARIO` / `HOTEL_TPVV_PASSWORD` | Usuario y contraseña del comercio en el TPVV |
| `HOTEL_TPVV_URL` | Opcional: otra dirección de su API |
| `HOTEL_TPVV_TIMEOUT` | Opcional: espera máxima, `PT10S` por defecto |
| `HOTEL_TPVV_SIMULADO` | Opcional, solo en local: `false` para que no se ofrezca el pago con tarjeta si faltan las credenciales |

## Base de datos y migraciones

El esquema lo crea **Flyway** al arrancar el backend, a partir de los scripts de `backend/src/main/resources/db/migration`.
`V1__esquema_inicial.sql` es el modelo de datos descrito en [docs/Diagramas.md](docs/Diagramas.md).

- Una migración ya aplicada **no se edita**: cualquier cambio del modelo va en un fichero nuevo (`V2__descripcion.sql`, `V3__...`).
- Si tu BD local se queda desfasada o con datos de prueba, bórrala y deja que Flyway la regenere: `docker compose down -v` y después `docker compose up -d`.
- Si cambias el nombre o borras un fichero de migración, ejecuta `./mvnw clean` para que no quede la copia antigua en `target/`.

## Datos de prueba (seeds)

La primera vez que arranca el backend sobre una base de datos vacía se cargan, según los mockups:

- `db/catalogo/R__catalogo_de_prueba.sql`: 40 habitaciones, 3 salas, periodos de temporada, tarifas, suplementos e instalaciones. También se carga en la API desplegada.
- `db/seed/R__datos_de_prueba.sql`: usuarios, bloqueos, reservas y pagos. Solo en local. Las fechas de reservas y bloqueos son relativas al día de la carga.

Cuentas de prueba (contraseña de todas: `Imperial2026!`). En la web se entra con «Iniciar sesión», en la cabecera; con la API se obtiene un token (ver [API REST](#api-rest)).

| Rol | Correo |
|---|---|
| Webmaster | `elena.ortiz@hotelimperial.example` |
| Recepción | `maria.gil@hotelimperial.example` |
| Cliente | `lucia.martinez@example.com` |

- El catálogo solo se carga si no hay espacios, y el resto si no hay usuarios. Para recargarlo (por ejemplo, tras cambiarlo o para actualizar las fechas): `docker compose down -v`, `docker compose up -d` y arrancar el backend.
- Para arrancar sin datos de prueba: variable de entorno `FLYWAY_LOCATIONS=classpath:db/migration`, sobre una base de datos nueva.

## Guía de demo

Con la aplicación arrancada en local (base de datos, backend y frontend) y los datos de prueba cargados, en <http://localhost:4200>. Los correos llegan a Mailpit (<http://localhost:8025>) y el pago con tarjeta usa el TPVV simulado, salvo que se configure el de verdad ([Pago con tarjeta](#pago-con-tarjeta-tpvv)).

**Webmaster** (`elena.ortiz@hotelimperial.example`)

1. **Panel** (`/admin`): resumen del mes (reservas, estancias, ocupación media e ingresos) y acceso a las secciones.
2. **Catálogo** (`/admin/catalogo`): habitaciones, tipos de habitación, salas, temporadas, tarifas, suplementos, instalaciones y fotos. Probar a crear una temporada y su tarifa, y a subir una foto: se ve en la web pública.
3. **Usuarios** (`/admin/usuarios`): buscar y filtrar por rol o estado; dar de alta una cuenta de recepción (le llega el enlace de activación a Mailpit); cambiarle el rol o el correo (avisa de lo que pasa antes de guardar); desactivarla y activarla. Borrar a `lucia.martinez@example.com` no se puede porque tiene reservas, y se ofrece desactivarla. En su propia cuenta el webmaster no puede cambiarse el rol.
4. **Informes** (`/admin/informes`): reservas, ocupación, ingresos y uso de salas de un rango de fechas, por día o por mes, con exportación a CSV y PDF. Solo totales, sin datos personales.
5. **Mensajes** (`/admin/mensajes`): los enviados desde el formulario de contacto.

**Pago con tarjeta** (con una cuenta de cliente, por ejemplo `lucia.martinez@example.com`)

1. Buscar disponibilidad, elegir una habitación con la entrada a más de 48 horas y, al reservar, «Pago con tarjeta». El espacio queda retenido 10 minutos.
2. **Tarjeta rechazada**: elegir «Tarjeta que se rechaza» y pagar. La reserva sigue pendiente y se puede volver a intentar mientras dura la retención.
3. **Tarjeta aceptada**: elegir «Tarjeta que se acepta» y pagar. La reserva queda confirmada y llega el correo de confirmación.
4. **Cancelación con devolución**: en «Mis reservas», cancelar esa reserva. El importe se devuelve a la tarjeta por el TPVV (al momento con el simulado; si el TPVV falla, se reintenta cada minuto) y el pago pasa a «Reembolsado». Con menos de 48 horas para la entrada no se puede cancelar desde la web: se indica que se llame a recepción.
5. **Sin pagar**: si se deja pasar la retención de 10 minutos sin pagar, la reserva se cancela sola y el espacio vuelve a estar libre.

## Comprobación del entorno («hola mundo»)

| Qué | URL | Resultado esperado |
|---|---|---|
| Frontend + backend + BD | http://localhost:4200/estado | Página «Estado del sistema» con el mensaje del backend, las versiones de Spring Boot y Java y la versión de PostgreSQL |
| Endpoint del backend | http://localhost:8080/api/hola | JSON con `mensaje`, `springBoot`, `java`, `baseDatos` |
| Estado del backend | http://localhost:8080/actuator/health | `"status": "UP"` (incluye la BD) |

El endpoint `/api/hola` ejecuta `SELECT version()` en PostgreSQL, así que si responde está comprobada toda la cadena: navegador → Angular → proxy → Spring Boot → PostgreSQL.

## API REST

El backend expone una API REST en `/api/v1`: catálogo del hotel (habitaciones, salas, tarifas, temporadas, suplementos, instalaciones y fotos), búsqueda de disponibilidad con precio, reservas con pago en el hotel o con tarjeta, área de cliente, recepción y, para el webmaster, el mantenimiento del catálogo y de los usuarios y los informes. Las operaciones privadas piden un token JWT.

| Qué | Dónde |
|---|---|
| Guía de interoperación (para otros grupos) | [docs/API-interoperacion.md](docs/API-interoperacion.md) · [OpenAPI](docs/api/openapi-interoperacion.yaml) |
| Documentación completa de la API (equipo) | [docs/API.md](docs/API.md) · [OpenAPI](docs/api/openapi.yaml) |
| API publicada (Render) | https://hotel-imperial-api.onrender.com/api/v1 · [Swagger UI](https://hotel-imperial-api.onrender.com/swagger-ui.html) |
| Swagger UI en local (con el backend arrancado) | http://localhost:8080/swagger-ui.html |

## Despliegue (API pública en Render)

La API está **publicada en <https://hotel-imperial-api.onrender.com>** (Swagger en <https://hotel-imperial-api.onrender.com/swagger-ui.html>). Se despliega en [Render](https://render.com) con el plan gratuito, desde la rama `develop`. Lo describe [render.yaml](render.yaml): un servicio web que construye la imagen de [backend/Dockerfile](backend/Dockerfile). La base de datos es un PostgreSQL 17 en [Neon](https://neon.com), también con el plan gratuito. Solo se despliega la API, no el frontend.

**Datos de la API desplegada**: el esquema y el catálogo de prueba, **sin las cuentas de prueba** (su contraseña es pública). El único usuario es un webmaster cuyo correo y contraseña se definen en Render con variables de entorno, y que no se publican.

### Primera vez

1. Crear en https://console.neon.tech un proyecto con PostgreSQL 17 en Frankfurt, la misma región que el servicio de Render. En **Connect**, desactivar **Connection pooling** y copiar los datos de la conexión.
2. Entrar en https://dashboard.render.com con la cuenta de GitHub y dar acceso al repositorio.
3. **New → Blueprint**, elegir este repositorio y la rama `develop`. Render lee `render.yaml`.
4. Rellenar las variables que pide:
   - `DB_URL`: `jdbc:postgresql://HOST/BASE?sslmode=require`, sin usuario ni contraseña.
   - `DB_USER` y `DB_PASSWORD`: el usuario y la contraseña de Neon.
   - `HOTEL_WEBMASTER_EMAIL`: correo del webmaster de la API desplegada.
   - `HOTEL_WEBMASTER_PASSWORD`: su contraseña (al menos 12 caracteres). No se publica en ningún sitio.
   - `HOTEL_TPVV_USUARIO` y `HOTEL_TPVV_PASSWORD`: la cuenta del comercio en el TPVV.
5. **Apply**. La primera construcción tarda unos minutos. Al terminar, el servicio `hotel-imperial-api` tiene una URL `https://….onrender.com`: la API está en `/api/v1` y Swagger en `/swagger-ui.html`.

Cada cambio que entra en `develop` se vuelve a desplegar solo.

### Variables de entorno

| Variable | Valor |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `prod` (sin cuentas de prueba, detalles de salud ocultos) |
| `DB_URL` / `DB_USER` / `DB_PASSWORD` | La conexión a la BD de Neon |
| `DATABASE_URL` | Alternativa a las tres anteriores: `postgresql://usuario:clave@host/bd`. Solo se usa si no está `DB_URL` |
| `HOTEL_JWT_SECRETO` | Secreto de los tokens; Render lo genera |
| `HOTEL_WEBMASTER_EMAIL` / `HOTEL_WEBMASTER_PASSWORD` | Cuenta del webmaster. Al cambiar la contraseña y volver a desplegar, se actualiza |
| `HOTEL_TPVV_USUARIO` / `HOTEL_TPVV_PASSWORD` | Cuenta del comercio en el [TPVV](#pago-con-tarjeta-tpvv). Sin ellas, no se ofrece el pago con tarjeta |
| `HOTEL_URL_PUBLICA` | Opcional: URL pública para Swagger. En Render se toma sola de `RENDER_EXTERNAL_URL` |

### Limitaciones del plan gratuito

- El servicio **se duerme tras 15 minutos sin peticiones**; la siguiente tarda alrededor de un minuto en responder.
- La **base de datos de Neon no caduca**, pero tiene límites: 1 GB de datos y 100 horas de cómputo (CU-hora) al mes. Si se agotan las horas, se para hasta el mes siguiente. Por eso no conviene mantener la API despierta con visitas periódicas.
- Para usar otra base de datos, cambiar `DB_URL`, `DB_USER` y `DB_PASSWORD` en Render y volver a desplegar. Al arrancar sobre una BD vacía, Flyway crea el esquema y carga el catálogo; los datos anteriores no se copian.
- Las fotos subidas se guardan en la base de datos, así que no se pierden al dormirse o redesplegar el servicio.

### Probar la imagen en local

```bash
docker build -t hotel-api backend
docker run --rm -p 10000:10000 -e PORT=10000 \
  -e DATABASE_URL=postgresql://hotel:hotel@host.docker.internal:5432/hotel \
  -e HOTEL_JWT_SECRETO=un-secreto-de-al-menos-32-caracteres-para-probar \
  -e HOTEL_WEBMASTER_EMAIL=webmaster@prueba.example -e HOTEL_WEBMASTER_PASSWORD=una-clave-larga \
  hotel-api
```

## Pruebas

Cada bloque se ejecuta desde la raíz del repositorio.

```bash
cd backend
./mvnw test        # macOS y Linux
mvnw.cmd test      # Windows (PowerShell o cmd)
```

```bash
cd frontend
npm test -- --watch=false
```

Las pruebas del backend no necesitan la base de datos de `docker compose`. Las de los informes y el pago con tarjeta (16, en `InformesServiceTest` y `PagoTarjetaTest`) usan un PostgreSQL temporal (Testcontainers), así que necesitan **Docker arrancado**: sin él se omiten sin dar error y las demás se ejecutan igual. Para dar por buena una versión, el resumen tiene que decir `Skipped: 0`.

## Puertos

| Servicio | Puerto |
|---|---|
| Frontend (ng serve) | 4200 |
| Backend (Spring Boot) | 8080 |
| PostgreSQL | 5432 |
| Adminer | 8081 |
| Mailpit (SMTP) | 1025 |
| Mailpit (bandeja web) | 8025 |
