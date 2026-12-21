# API REST del Hotel Imperial — Grupo 4

API del sitio web del Hotel Imperial (Ingeniería Web). Expone el catálogo del hotel (habitaciones, salas, tarifas, temporadas, suplementos, instalaciones y fotos), la búsqueda de disponibilidad con precio, la reserva web con pago en el hotel o con tarjeta, el área de cliente (sus reservas y su perfil) y el mantenimiento del catálogo y de los usuarios por el webmaster.

> Esta es la referencia **completa**, para el equipo. Para otros grupos que quieran usar la API está la [guía de interoperación](API-interoperacion.md), con solo las consultas públicas.

**Contacto**: Mario Cano · mca119@alu.ua.es · +34 651 496 950

| | |
|---|---|
| URL base | Publicada: `https://hotel-imperial-api.onrender.com/api/v1` · En local: `http://localhost:8080/api/v1` |
| Formato | JSON (UTF-8). Errores en `application/problem+json` (RFC 9457) |
| Autenticación | Token JWT en la cabecera `Authorization: Bearer <token>` (para reservar y para escribir) |
| Especificación OpenAPI 3 | Completa: [`docs/api/openapi.yaml`](api/openapi.yaml) · Interoperación: [`docs/api/openapi-interoperacion.yaml`](api/openapi-interoperacion.yaml) (se pueden abrir en <https://editor.swagger.io>) |
| Documentación interactiva | Swagger UI en <https://hotel-imperial-api.onrender.com/swagger-ui.html> (o `http://localhost:8080/swagger-ui.html` en local). Selector arriba a la derecha: «Interoperación» o «Completa» |
| CORS | Abierto a cualquier origen (sin cookies), para que la usen otras webs |

## Índice

1. [Cómo probarla](#1-cómo-probarla)
2. [Convenciones](#2-convenciones)
3. [Autenticación y roles](#3-autenticación-y-roles)
4. [Errores](#4-errores)
5. [Resumen de endpoints](#5-resumen-de-endpoints)
6. [Disponibilidad y precios](#6-disponibilidad-y-precios)
7. [Catálogo](#7-catálogo)
8. [Contacto](#8-contacto)
9. [Reservas](#9-reservas)
10. [Área de cliente](#10-área-de-cliente)
    - [10c. Informes del webmaster](#10c-informes-del-webmaster)
    - [10d. Usuarios](#10d-usuarios)
11. [Reglas de negocio que aplica la API](#11-reglas-de-negocio-que-aplica-la-api)
12. [Mantener esta documentación](#12-mantener-esta-documentación)

---

## 1. Cómo probarla

1. Arrancar la base de datos y el backend como indica el [README](../README.md) (`docker compose up -d` y `mvnw spring-boot:run` en `backend/`).
2. Abrir **http://localhost:8080/swagger-ui.html** (o la API publicada, <https://hotel-imperial-api.onrender.com/swagger-ui.html>; ahí no existen las cuentas de prueba, solo el webmaster del despliegue). Cada operación tiene el botón *Try it out*.
3. Para las operaciones protegidas: ejecutar `POST /api/v1/auth/token` con una cuenta de prueba, copiar `accessToken`, pulsar **Authorize** (arriba a la derecha) y pegarlo.

Cuentas de los datos de prueba (contraseña de todas: `Imperial2026!`):

| Rol | Correo | Puede |
|---|---|---|
| Webmaster | `elena.ortiz@hotelimperial.example` | Leer y mantener el catálogo, y ver los informes |
| Recepción | `maria.gil@hotelimperial.example` | Leer, incluidos los elementos desactivados u ocultos |
| Cliente | `lucia.martinez@example.com` | Leer |

Los `id` de los ejemplos son los que genera el seed sobre una base de datos nueva; pueden variar.

---

## 2. Convenciones

- **Rutas** en español y en plural: `/api/v1/habitaciones`, `/api/v1/salas/{id}`. La versión va en la ruta (`v1`).
- **Campos** en camelCase: `fechaInicio`, `superficieM2`.
- **Fechas** en ISO 8601: días `AAAA-MM-DD` (`2027-06-28`), horas `HH:mm` (`09:00`). Todas en la zona del hotel, **Europe/Madrid**.
- **Precios** en euros, con IVA incluido y 2 decimales.
- **Enumerados** en mayúsculas: `HABITACION`/`SALA`, `BAJA`/`MEDIA`/`ALTA`, `NOCHE`/`PERSONA`/`HORA`, `PUBLICO`/`SOLO_ALOJADOS`, `CLIENTE`/`RECEPCION`/`WEBMASTER`.
- Una **habitación o sala** es un *espacio*: su `id` es el del espacio, y es el que se usa en `/espacios/{id}/fotos`.
- El **precio** depende del **tipo de habitación** (o de la sala) y de la **temporada**: las tarifas están en el tipo de habitación (por noche) y en la sala (por hora). Una habitación se cobra al precio de su tipo.
- **Métodos y códigos**:

| Operación | Método | Respuesta correcta |
|---|---|---|
| Listar | `GET /recurso` | `200` con un array (puede estar vacío) |
| Obtener | `GET /recurso/{id}` | `200` |
| Crear | `POST /recurso` | `201` con el recurso creado y la cabecera `Location` |
| Modificar | `PUT /recurso/{id}` | `200` con el recurso modificado. Sustituye todos los campos |
| Borrar | `DELETE /recurso/{id}` | `204` sin cuerpo (habitaciones y salas: ver [baja](#baja-de-habitaciones-y-salas)) |

Los listados no se paginan: el catálogo es pequeño (40 habitaciones, 3 salas).

---

## 3. Autenticación y roles

La lectura del catálogo y la búsqueda de disponibilidad son **públicas**, igual que la web escaparate (RF-12). Crear, modificar y borrar exige un token de un usuario **WEBMASTER** (RF-08). El token se obtiene al iniciar sesión con el correo y la contraseña de una cuenta activada.

Cada token pertenece a una **sesión** (tabla `sesion`). La sesión deja de valer, y con ella su token (`401`), cuando:

- se cierra con `POST /api/v1/auth/logout`;
- caduca: **8 horas** después de iniciarla, o **30 días** con «Recordarme» (RNF-06);
- sin «Recordarme», pasan **30 minutos sin ninguna petición** (RNF-06; la web debe avisar un minuto antes);
- la cuenta deja de estar activa (desactivada por el webmaster, por ejemplo).

### `POST /api/v1/auth/token` — iniciar sesión

```http
POST /api/v1/auth/token
Content-Type: application/json

{ "email": "elena.ortiz@hotelimperial.example", "password": "Imperial2026!", "recordar": false }
```

```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJob3RlbC1pbXBlcmlhbCIs...",
  "tokenType": "Bearer",
  "expiresIn": 28800,
  "usuario": { "id": 2, "nombre": "Elena", "apellidos": "Ortiz",
               "email": "elena.ortiz@hotelimperial.example", "rol": "WEBMASTER", "estado": "ACTIVO" },
  "sesion": { "recordar": false, "caducaEn": "2026-12-04T03:03:15Z", "inactividadMaximaSegundos": 1800 }
}
```

- `recordar` es opcional (por defecto `false`). Con `true`, la sesión dura 30 días y no se cierra por inactividad.
- El token es un JWT firmado (HS256) que caduca a la vez que la sesión (`expiresIn` en segundos). Lleva el id del usuario (`sub`), su correo, nombre y rol, y el identificador de la sesión (`sid`). En la BD solo se guarda el hash de ese identificador.
- `sesion.inactividadMaximaSegundos` dice a la web cuándo debe avisar de que la sesión se va a cerrar; es `null` con «Recordarme».
- La sesión guarda el dispositivo («Chrome · Windows»), sacado de la cabecera `User-Agent`, para que el cliente reconozca sus sesiones (RF-31).
- Si el correo no existe, la contraseña es incorrecta o la cuenta no está activada (pendiente de activar o desactivada), la respuesta es siempre la misma: `401` «Correo o contraseña incorrectos.». Así no se revela qué correos tienen cuenta (RNF-07).

Se usa en las peticiones protegidas así:

```http
DELETE /api/v1/temporadas/periodos/21
Authorization: Bearer eyJhbGciOiJIUzI1NiJ9...
```

### `POST /api/v1/auth/logout` — cerrar sesión

Cierra la sesión del token enviado y responde `204`. A partir de ese momento, ese token devuelve `401`.

### `GET /api/v1/auth/yo` — usuario de la sesión

Devuelve los datos del usuario al que pertenece el token, con su `rol` (para llevarlo a su panel) y el `estado` de su cuenta (`401` sin token válido).

> Un token de una sesión cerrada o caducada devuelve `401` **en cualquier petición, también en las públicas**. Si la web recibe un `401`, debe olvidar el token y seguir sin sesión.

### Registro y activación de la cuenta

El registro es **público** (CU-02, RF-21, RNF-08) y nunca envía una contraseña por correo (RF-06): crea la cuenta en `PENDIENTE_ACTIVACION` y envía al correo un enlace de un solo uso (`/activar?token=…`) que caduca en 24 horas.

#### `POST /api/v1/auth/registro` — registrar un cliente nuevo

```http
POST /api/v1/auth/registro
Content-Type: application/json

{
  "nombre": "Carlos",
  "apellidos": "Navarro Gómez",
  "fechaNacimiento": "1995-04-12",
  "nacionalidad": "Española",
  "email": "carlos.navarro@example.com",
  "telefono": "+34 612 345 678",
  "paisResidencia": "España",
  "codigoPostal": "03001",
  "ciudad": "Alicante",
  "privacidad": true,
  "aceptaBoletin": false
}
```

- Responde `202` con un mensaje neutro y un identificador (`{"mensaje": "…", "identificador": "…"}`), exista o no el correo (RNF-07). El identificador sirve para esperar la activación durante una reserva (ver más abajo); fuera de ella se puede ignorar.
- Si el correo ya pertenece a una cuenta `ACTIVO` o `DESACTIVADO`, no se crea nada ni se envía correo; si sigue en `PENDIENTE_ACTIVACION`, se reenvía un enlace nuevo invalidando el anterior.
- `aceptaBoletin` es opcional (`false` por defecto). Todos los demás campos son obligatorios y `privacidad` debe ser `true` (`400` con `errores` si falta alguno o el formato no es válido).

#### `POST /api/v1/auth/activar` — activar la cuenta con el enlace

Cuerpo `{"token": "…", "password": "Imperial2027!"}`. Responde `204`.

- Solo admite enlaces de tipo `ACTIVACION` que no hayan caducado ni se hayan usado (`410 Gone` si no vale, indicando que pida uno nuevo).
- La contraseña debe tener entre 8 y 72 caracteres, con al menos una letra y un número (`400` con `errores` si no).
- Guarda la contraseña cifrada (BCrypt), marca el correo como confirmado, gasta el enlace y pasa la cuenta a `ACTIVO`. A partir de entonces se puede iniciar sesión con `POST /api/v1/auth/token`.

#### `POST /api/v1/auth/activacion/reenviar` — reenviar el enlace de activación

Cuerpo `{"email": "carlos.navarro@example.com"}`. Responde `202` con un mensaje neutro (RNF-07). Solo envía un enlace nuevo (invalidando el anterior) si existe una cuenta en `PENDIENTE_ACTIVACION` con ese correo.

#### Registro durante una reserva: esperar la activación e iniciar sesión

El `identificador` que devuelve el registro permite saber si la cuenta ya está activada, aunque el enlace se abra en otro dispositivo, e iniciar la sesión sin volver a pedir la contraseña (RF-39, RF-42). Es aleatorio, de un solo uso, caduca en 24 horas y en la BD se guarda solo su hash. Un registro nuevo con el mismo correo invalida el anterior.

| Método | Ruta | Cuerpo | Respuesta |
|---|---|---|---|
| `POST` | `/api/v1/auth/activacion/estado` | `{"identificador": "…"}` | `200` con `{"activada": true}` o `false`. No lo gasta: la web lo consulta cada 4 segundos |
| `POST` | `/api/v1/auth/activacion/sesion` | `{"identificador": "…"}` | `200` con la misma respuesta que `/auth/token` (sesión sin «Recordarme»); gasta el identificador. `409` si la cuenta aún no está activada |

- Las dos son públicas y responden `410 Gone` si el identificador ha caducado, ya se ha canjeado o no existe: hay que iniciar sesión con la contraseña.
- Si el correo ya tenía cuenta, `activada` es siempre `false`, igual que con una cuenta sin activar (RNF-07).
- Solo da sesión a cuentas de cliente **sin reservas**. Si recepción ya había creado la cuenta con una reserva, quien se registra con ese correo podría no ser su dueño: la persona activa la cuenta y entra con su contraseña.

### Recuperación de contraseña olvidada

#### `POST /api/v1/auth/recuperar` — pedir enlace de recuperación

Cuerpo `{"email": "lucia.martinez@example.com"}`. Responde `202` con un mensaje neutro (`{"mensaje": "…"}`), exista o no la cuenta (RNF-07). Si existe una cuenta `ACTIVO` con ese correo, crea un `token_acceso` de tipo `RECUPERACION` (caduca en 15 min, invalidando los anteriores) y envía el enlace `/nueva-contrasena?token=…`.

#### `POST /api/v1/auth/nueva-contrasena` — establecer nueva contraseña

Cuerpo `{"token": "…", "password": "Imperial2027!"}`. Responde `204`.

- Solo admite enlaces de tipo `RECUPERACION` vigentes y sin usar (`410 Gone` si ha caducado o ya se ha usado).
- Valida la regla de contraseña (8–72 caracteres, al menos una letra y un número; `400` con `errores` si no).
- Guarda la contraseña cifrada (BCrypt), marca el enlace como usado y **cierra todas las sesiones abiertas** del usuario (sus tokens anteriores pasan a devolver `401`).

### Enlaces de un solo uso: elegir la contraseña

Las contraseñas nunca se envían por correo (RF-06). El usuario recibe un enlace con un `token` de un solo uso (`/activar?token=…` o `/nueva-contrasena?token=…` en la web) y elige su contraseña con él (CU-17):

- **Activación**: cuenta nueva; caduca en 24 h.
- **Recuperación**: cambio de contraseña desde el perfil u olvido de la contraseña; caduca en 15 min.

Pedir otro enlace del mismo tipo invalida el anterior. Estos dos endpoints **no requieren sesión**.

#### `POST /api/v1/auth/enlace` — comprobar un enlace

Cuerpo `{"token": "…"}`. Si el enlace vale, devuelve `{"tipo": "RECUPERACION", "nombre": "Lucía", "email": "…", "caducaEn": "…"}`; si ha caducado, ya se ha usado o no existe, `410 Gone`. La web lo usa al abrir el enlace, antes de pedir la contraseña.

#### `POST /api/v1/auth/contrasena` — elegir la contraseña

Cuerpo `{"token": "…", "password": "Imperial2027!"}`. Responde `204`.

- La contraseña debe tener entre 8 y 72 caracteres, con al menos una letra y un número (`400` si no).
- Se guarda cifrada (BCrypt), el enlace queda gastado y el correo, confirmado.
- Una cuenta pendiente de activar pasa a `ACTIVO`.
- Con un enlace de **recuperación** se cierran todas las sesiones del usuario.
- Enlace caducado, usado o inexistente → `410`.

### Roles

Cada rol incluye los permisos de los anteriores (RNF-02): `CLIENTE` < `RECEPCION` < `WEBMASTER`.

| Acción | Sin token | CLIENTE | RECEPCION | WEBMASTER |
|---|:-:|:-:|:-:|:-:|
| Leer el catálogo y buscar disponibilidad | ✔ | ✔ | ✔ | ✔ |
| Reservar, y consultar y cancelar sus reservas (hasta 48 h antes) | — | ✔ | ✔ | ✔ |
| Consultar y cancelar cualquier reserva, sin límite de tiempo | — | — | ✔ | ✔ |
| Área de cliente: sus reservas, perfil, sesiones y datos | — | ✔ | ✔ | ✔ |
| Eliminar su propia cuenta | — | ✔ | — | — |
| Ver habitaciones/salas desactivadas e instalaciones ocultas | — | — | ✔ | ✔ |
| Crear, modificar y borrar | — | — | — | ✔ |
| Ver y exportar los informes | — | — | — | ✔ |
| Mantener las cuentas de usuario | — | — | — | ✔ |

Sin token, una petición protegida devuelve `401`; con un token de un rol insuficiente, `403`. Si se envía un token caducado o manipulado, la API responde `401` aunque el endpoint sea público.

---

## 4. Errores

Todos los errores siguen el formato *Problem Details* (RFC 9457) con `Content-Type: application/problem+json`:

```json
{
  "type": "about:blank",
  "title": "Conflicto con el estado actual",
  "status": 409,
  "detail": "Se solapa con el periodo 14 (ALTA, del 2027-07-01 al 2027-08-31)."
}
```

Los errores de validación (`400`) añaden `errores`, con el campo y el motivo de cada uno, para poder mostrarlos junto al campo sin borrar lo escrito (RNF-09):

```json
{
  "title": "Datos no válidos",
  "status": 400,
  "detail": "Revisa los campos indicados en «errores».",
  "errores": [
    { "campo": "fechaInicio", "mensaje": "no debe ser nulo" },
    { "campo": "fechaFin", "mensaje": "no debe ser nulo" }
  ]
}
```

| Código | Cuándo |
|---|---|
| `400` | Cuerpo que no es JSON válido, falta un campo o parámetro obligatorio, o un valor no cumple su formato o rango |
| `401` | Falta el token, no es válido, ha caducado o su sesión está cerrada; o credenciales incorrectas en `/auth/token` |
| `403` | El rol del token no permite la operación |
| `404` | El recurso no existe, o está desactivado u oculto y quien lo pide no es personal del hotel |
| `409` | Choca con datos existentes: número de habitación o nombre repetido, periodos de temporada solapados, elemento en uso |
| `413` | La imagen subida supera los 5 MB |
| `415` | El fichero subido no es una imagen JPEG, PNG o WebP (o está vacío), o el cuerpo no tiene el tipo esperado |
| `422` | Petición bien formada que incumple una regla de negocio: fechas pasadas, salida no posterior a la entrada, fecha sin temporada, suplemento de habitación en una sala… |

---

## 5. Resumen de endpoints

🔓 público · token: cualquier sesión · 🔒 token de WEBMASTER

| Método | Ruta | | Descripción |
|---|---|:-:|---|
| `POST` | `/auth/registro` | 🔓 | Registrar una cuenta nueva de cliente y enviar el enlace de activación |
| `POST` | `/auth/activar` | 🔓 | Activar la cuenta y elegir la contraseña con el enlace de activación |
| `POST` | `/auth/activacion/reenviar` | 🔓 | Reenviar el enlace de activación (respuesta neutra) |
| `POST` | `/auth/activacion/estado` · `/auth/activacion/sesion` | 🔓 | Con el identificador del registro: saber si la cuenta se ha activado / iniciar sesión sin volver a pedir la contraseña |
| `POST` | `/auth/recuperar` | 🔓 | Solicitar enlace de recuperación de contraseña (15 min, respuesta neutra) |
| `POST` | `/auth/nueva-contrasena` | 🔓 | Guardar nueva contraseña con enlace de recuperación y cerrar sesiones |
| `POST` | `/auth/token` | 🔓 | Iniciar sesión (obtener un token) |
| `POST` | `/auth/logout` | token | Cerrar sesión |
| `GET` | `/auth/yo` | token | Usuario de la sesión |
| `POST` | `/auth/enlace` · `/auth/contrasena` | 🔓 | Comprobar un enlace del correo / elegir la contraseña con él |
| `GET` | `/disponibilidad/habitaciones` | 🔓 | Tipos de habitación libres entre dos fechas, con precio |
| `GET` | `/disponibilidad/salas` | 🔓 | Salas libres en una franja o día completo, con precio |
| `GET` | `/tipos-habitacion` · `/tipos-habitacion/{id}` | 🔓 | Listar / obtener tipos de habitación |
| `POST` · `PUT` · `DELETE` | `/tipos-habitacion` · `/tipos-habitacion/{id}` | 🔒 | Crear / modificar / borrar |
| `GET` | `/habitaciones` · `/habitaciones/{id}` | 🔓 | Listar (con filtros) / obtener habitaciones |
| `POST` · `PUT` · `DELETE` | `/habitaciones` · `/habitaciones/{id}` | 🔒 | Crear / modificar / dar de baja |
| `GET` | `/salas` · `/salas/{id}` | 🔓 | Listar (con filtros) / obtener salas |
| `POST` · `PUT` · `DELETE` | `/salas` · `/salas/{id}` | 🔒 | Crear / modificar / dar de baja |
| `GET` | `/tarifas` | 🔓 | Todas las tarifas (tipo de habitación o sala × temporada) |
| `GET` | `/tipos-habitacion/{id}/tarifas` · `/salas/{id}/tarifas` | 🔓 | Tarifas de un tipo de habitación o de una sala |
| `PUT` | `/tipos-habitacion/{id}/tarifas` · `/salas/{id}/tarifas` | 🔒 | Cambiar esas tarifas |
| `GET` | `/temporadas` · `/temporadas/{id}` | 🔓 | Las tres temporadas con sus periodos |
| `GET` | `/temporadas/periodos` · `/temporadas/periodos/{id}` | 🔓 | Listar (por rango) / obtener periodos de temporada |
| `POST` · `PUT` · `DELETE` | `/temporadas/periodos` · `/temporadas/periodos/{id}` | 🔒 | Crear / modificar / borrar periodos |
| `GET` | `/suplementos` · `/suplementos/{id}` | 🔓 | Listar (por ámbito) / obtener suplementos |
| `POST` · `PUT` · `DELETE` | `/suplementos` · `/suplementos/{id}` | 🔒 | Crear / modificar / borrar |
| `GET` | `/instalaciones` · `/instalaciones/{id}` | 🔓 | Listar / obtener instalaciones del escaparate |
| `POST` · `PUT` · `DELETE` | `/instalaciones` · `/instalaciones/{id}` | 🔒 | Crear / modificar / borrar |
| `GET` | `/espacios/{id}/fotos` · `/instalaciones/{id}/fotos` | 🔓 | Fotos de un espacio o instalación |
| `POST` | `/espacios/{id}/fotos` · `/instalaciones/{id}/fotos` | 🔒 | Subir una foto (fichero) |
| `GET` | `/fotos/{id}/imagen` | 🔓 | Imagen de una foto subida |
| `PUT` · `DELETE` | `/fotos/{id}` | 🔒 | Cambiar orden o principal / borrar una foto |
| `POST` | `/contacto` | 🔓 | Enviar un mensaje del formulario de contacto |
| `GET` | `/contacto` | 🔒 | Listar los mensajes recibidos (solo WEBMASTER) |
| `POST` | `/reservas` | token | Reservar una habitación o una sala (pago en el hotel o con tarjeta) |
| `POST` | `/reservas/{localizador}/pago` | token | Pagar con tarjeta una reserva retenida |
| `GET` | `/pagos/tarjeta` | 🔓 | Si se puede pagar con tarjeta |
| `GET` | `/reservas/{localizador}` | token | Consultar una reserva propia (el personal, cualquiera) |
| `POST` | `/reservas/{localizador}/cancelar` | token | Cancelar una reserva |
| `GET` | `/mis-reservas` · `/mis-reservas/{localizador}` | token | Mis reservas por estado / una de ellas |
| `PATCH` | `/mis-reservas/{localizador}` | token | Cambiar las fechas (o simular el cambio) |
| `POST` | `/mis-reservas/{localizador}/cancelar` | token | Cancelar con motivo |
| `GET` | `/mis-reservas/{localizador}/justificante` · `/calendario` | token | Justificante PDF / evento `.ics` |
| `GET` · `PATCH` · `DELETE` | `/perfil` | token | Ver / editar el perfil / eliminar la cuenta |
| `POST` | `/perfil/cambio-contrasena` | token | Enviar el enlace para cambiar la contraseña |
| `GET` · `DELETE` | `/perfil/sesiones` · `/perfil/sesiones/{id}` | token | Ver las sesiones / cerrar las demás o una |
| `GET` | `/perfil/datos` | token | Descargar mis datos (JSON) |
| `GET` | `/recepcion/panel` | RECEPCION | Panel del día: llegadas, salidas, ocupación y bloqueos |
| `GET` | `/recepcion/reservas` | RECEPCION | Buscar reservas (localizador, cliente, teléfono, estado, entrada, tipo) |
| `POST` | `/recepcion/reservas` | RECEPCION | Crear reserva presencial/telefónica (cliente nuevo o existente) |
| `PATCH` | `/recepcion/reservas/{localizador}` | RECEPCION | Modificar fechas de cualquier reserva sin límite de 48 h |
| `POST` | `/recepcion/reservas/{localizador}/cancelar` | RECEPCION | Cancelar cualquier reserva sin límite de 48 h y enviar correo |
| `POST` | `/recepcion/reservas/{localizador}/pagos` | RECEPCION | Registrar cobro en el hotel (`EN_HOTEL`, `PAGADO`) |
| `GET` | `/recepcion/pagos/pendientes` | RECEPCION | Reservas activas con importe pendiente de cobro |
| `GET` | `/recepcion/clientes` · `/recepcion/clientes/alojados` | RECEPCION | Directorio de clientes / clientes alojados hoy con cobros pendientes |
| `POST` | `/recepcion/bloqueos` | RECEPCION | Bloquear una habitación o sala (409 con `reservasAfectadas` si hay solape) |
| `DELETE` | `/recepcion/bloqueos/{id}` | RECEPCION | Desbloquear un espacio |
| `GET` | `/informes/resumen` · `/reservas` · `/ocupacion` · `/ingresos` · `/salas` | 🔒 | Informes agregados por rango de fechas |
| `GET` | `/informes/{tipo}/export` | 🔒 | Exportar un informe en CSV o PDF |
| `GET` | `/usuarios` · `/usuarios/{id}` | 🔒 | Listar (con filtros) / obtener usuarios |
| `POST` · `PUT` · `DELETE` | `/usuarios` · `/usuarios/{id}` | 🔒 | Crear / modificar / borrar (solo sin reservas ni bloqueos) |
| `PATCH` | `/usuarios/{id}/estado` | 🔒 | Activar o desactivar una cuenta |
| `POST` | `/usuarios/{id}/enlace` | 🔒 | Enviar el enlace de activación o de cambio de contraseña |

Todas las rutas cuelgan de `/api/v1`. El detalle de cada campo y respuesta está en la [especificación OpenAPI](api/openapi.yaml).

---

## 6. Disponibilidad y precios

Un espacio está **libre** si está activo y en el periodo pedido no tiene ningún bloqueo activo (RF-01), ni una reserva confirmada, ni una reserva pendiente de pago cuya retención de 10 minutos siga vigente (RF-02, RF-15).

Los precios tienen IVA incluido y **no incluyen suplementos** (régimen o servicios de sala), que se eligen al reservar.

### `GET /api/v1/disponibilidad/habitaciones`

Busca habitaciones libres desde el día de entrada (a partir de las **15:00**) hasta el de salida (hasta las **12:00**). Devuelve un resultado por **tipo de habitación**, porque el cliente reserva un tipo y el número se asigna al reservar. El precio es el de la habitación más barata de ese tipo que cumple los filtros. Se ordena por precio.

| Parámetro | Obligatorio | Descripción |
|---|:-:|---|
| `entrada` | ✔ | Día de entrada, `AAAA-MM-DD`. No puede ser pasado |
| `salida` | ✔ | Día de salida, posterior a la entrada. Máximo 60 noches |
| `huespedes` | | Número de huéspedes (1–20, por defecto 1). Solo habitaciones con plazas suficientes |
| `tipoId` | | Solo ese tipo de habitación |
| `vistas` | | `Mar`, `Jardín`, `Terraza`… (sin distinguir mayúsculas) |
| `planta` | | Número de planta |
| `precioMax` | | Precio **medio por noche** máximo |

```http
GET /api/v1/disponibilidad/habitaciones?entrada=2027-06-29&salida=2027-07-02&huespedes=2&vistas=mar
```

```json
{
  "entrada": "2027-06-29",
  "salida": "2027-07-02",
  "noches": 3,
  "huespedes": 2,
  "resultados": [
    {
      "tipo": { "id": 3, "nombre": "Doble vista mar",
                "descripcion": "Habitación con cama king, balcón y vistas al mar. Ideal para estancias en pareja.",
                "tarifas": { "baja": 95.00, "media": 120.00, "alta": 155.00 } },
      "plazas": 2,
      "vistas": "Mar",
      "superficieM2": 28,
      "habitacionesDisponibles": 13,
      "precioTotal": 395.00,
      "precioMedioNoche": 131.67,
      "desglose": [
        { "fecha": "2027-06-29", "temporada": "MEDIA", "precio": 120.00 },
        { "fecha": "2027-06-30", "temporada": "MEDIA", "precio": 120.00 },
        { "fecha": "2027-07-01", "temporada": "ALTA",  "precio": 155.00 }
      ],
      "foto": "/img/sin-foto.svg"
    }
  ]
}
```

El precio de cada noche es la tarifa del **tipo de habitación** en la **temporada** de esa fecha. La estancia del ejemplo cruza temporadas: las noches de junio se cobran a la tarifa media del tipo y la del 1 de julio a la alta (RF-16). La noche del día de salida no se cobra.

### `GET /api/v1/disponibilidad/salas`

Busca salas libres en un día, por franja de **horas completas** o por **día completo**. El día completo cuesta 8 veces la tarifa por hora (RF-17) y ocupa la sala todo el día.

| Parámetro | Obligatorio | Descripción |
|---|:-:|---|
| `fecha` | ✔ | Día, `AAAA-MM-DD`. No puede ser pasado |
| `horaInicio`, `horaFin` | Si no es día completo | `HH:mm` en punto (`09:00`), fin posterior al inicio. Si es hoy, el inicio no puede haber pasado |
| `diaCompleto` | | `true` para el día completo (no disponible para hoy). Se ignoran las horas |
| `asistentes` | | Por defecto 1. Solo salas con aforo suficiente (RF-20) |
| `equipamiento` | | Equipamiento exigido; se puede repetir (`&equipamiento=Proyector&equipamiento=Wifi`) y la sala debe tenerlo todo |

```http
GET /api/v1/disponibilidad/salas?fecha=2027-03-10&horaInicio=09:00&horaFin=13:00&asistentes=30&equipamiento=Proyector
```

```json
{
  "fecha": "2027-03-10",
  "horaInicio": "09:00",
  "horaFin": "13:00",
  "diaCompleto": false,
  "horasFacturadas": 4,
  "asistentes": 30,
  "resultados": [
    {
      "sala": {
        "id": 43, "nombre": "Sala Poniente", "aforo": 60,
        "descripcion": "Sala luminosa para reuniones y formación, con proyector y pizarra.",
        "superficieM2": 90, "activa": true,
        "equipamiento": ["Climatización", "Pizarra", "Proyector"],
        "servicios": [
          { "id": 5, "ambito": "SALA", "nombre": "Solo sala",      "precio": 0.00,  "unidad": "HORA" },
          { "id": 6, "ambito": "SALA", "nombre": "Con cátering",   "precio": 12.00, "unidad": "PERSONA" },
          { "id": 7, "ambito": "SALA", "nombre": "Con asistentes", "precio": 25.00, "unidad": "HORA" }
        ],
        "tarifas": { "baja": 40.00, "media": 40.00, "alta": 40.00 },
        "fotos": [ { "id": 42, "url": "/img/sin-foto.svg", "tipo": null, "tamanoBytes": null, "orden": 0, "principal": true } ]
      },
      "temporada": "BAJA",
      "precioHora": 40.00,
      "precioTotal": 160.00
    }
  ]
}
```

Errores propios de la disponibilidad (`422`): fecha u hora pasadas, salida no posterior a la entrada, más de 60 noches, franja que no es de horas completas y fechas sin temporada definida (en ese caso no se puede calcular el precio).

---

## 7. Catálogo

### Tipos de habitación — `/api/v1/tipos-habitacion`

El precio por noche de una habitación es el de su tipo en cada temporada (`tarifas`).

```json
{ "id": 3, "nombre": "Doble vista mar", "descripcion": "Habitación con cama king, balcón y vistas al mar.",
  "tarifas": { "baja": 95.00, "media": 120.00, "alta": 155.00 } }
```

- Para crear o modificar: `nombre` (obligatorio, único, máx. 80), `descripcion` (máx. 500) y `tarifas` (obligatorio: `baja`, `media` y `alta`, ≥ 0 y con 2 decimales como máximo; RF-11).
- `GET` / `PUT /tipos-habitacion/{id}/tarifas` consulta o cambia solo las tarifas. El cambio afecta a todas las habitaciones del tipo; las reservas ya hechas conservan su precio (RF-27).
- Un tipo con habitaciones no se puede borrar (`409`); al borrarlo se borran sus tarifas.

### Habitaciones — `/api/v1/habitaciones`

```json
{
  "id": 32,
  "numero": 401,
  "planta": 4,
  "tipo": { "id": 3, "nombre": "Doble vista mar", "descripcion": "…",
            "tarifas": { "baja": 95.00, "media": 120.00, "alta": 155.00 } },
  "plazas": 2,
  "vistas": "Mar",
  "superficieM2": 28,
  "activa": true,
  "fotos": [ { "id": 31, "url": "/img/sin-foto.svg", "tipo": null, "tamanoBytes": null, "orden": 0, "principal": true } ]
}
```

**Filtros de `GET /habitaciones`** (opcionales y combinables): `tipoId`, `planta`, `plazasMin`, `vistas` e `incluirInactivas` (solo tiene efecto con token de recepción o webmaster). Por ejemplo, `GET /habitaciones?vistas=mar&planta=4` devuelve las 401–404, 419 y 420.

**Crear o modificar** (`POST` / `PUT`): la habitación no lleva tarifas propias; se cobra al precio de su tipo.

```json
{
  "numero": 501,
  "planta": 5,
  "tipoId": 2,
  "plazas": 2,
  "vistas": "Jardín",
  "superficieM2": 24,
  "activa": true
}
```

| Campo | Reglas |
|---|---|
| `numero` | Obligatorio, positivo y **único** (`409` si se repite) |
| `planta` | Obligatorio, 0–50 |
| `tipoId` | Obligatorio; si el tipo no existe, `422` |
| `plazas` | Obligatorio, 1–20 |
| `vistas` | Opcional, máx. 40 |
| `superficieM2` | Opcional, positivo |
| `activa` | Opcional, por defecto `true`. En `PUT`, si se omite se mantiene |

#### Baja de habitaciones y salas

`DELETE /habitaciones/{id}` y `DELETE /salas/{id}`:

- Si el espacio **nunca ha tenido reservas ni bloqueos**, se borra con sus fotos (y, si es una sala, sus tarifas) → `204`.
- Si los ha tenido, **no se borra: se desactiva** (RF-28) → `200` con:

```json
{ "resultado": "DESACTIVADA",
  "mensaje": "La habitación tiene reservas o bloqueos: se ha desactivado en lugar de eliminarse." }
```

Un espacio desactivado no aparece en los listados públicos ni en la disponibilidad, y `GET` por id devuelve `404` salvo al personal. Se reactiva con un `PUT` con `"activa": true`.

### Salas — `/api/v1/salas`

El formato es el del ejemplo de disponibilidad de salas (campo `sala`). Cada sala tiene sus `tarifas` **por hora** en cada temporada, que también se consultan o cambian con `GET` / `PUT /salas/{id}/tarifas`.

**Filtros de `GET /salas`**: `aforoMin`, `equipamiento` (repetible) e `incluirInactivas`.

**Crear o modificar**:

```json
{
  "nombre": "Sala Levante",
  "aforo": 40,
  "descripcion": "Sala para formaciones con luz natural.",
  "superficieM2": 60,
  "activa": true,
  "equipamiento": ["Proyector", "Pizarra"],
  "servicioIds": [5, 6],
  "tarifas": { "baja": 30, "media": 30, "alta": 30 }
}
```

`nombre` es único (`409`). `servicioIds` son los suplementos que se podrán elegir al reservarla (RF-41) y **deben ser de ámbito `SALA`**; si no, `422`. `equipamiento` y `servicioIds` sustituyen a los anteriores. La baja funciona igual que en las habitaciones.

### Tarifas — `/api/v1/tarifas`

Cada tarifa es el precio de un **tipo de habitación** (por noche) o de una **sala** (por hora) en una **temporada**. `GET /tarifas` las lista todas:

```json
{ "id": 4, "temporadaId": 1, "temporada": "BAJA", "tipoHabitacionId": 3, "salaId": null, "precio": 95.00, "unidad": "NOCHE" }
```

Se cambian desde el tipo de habitación o la sala, las tres a la vez:

```http
PUT /api/v1/tipos-habitacion/3/tarifas
Authorization: Bearer eyJhbGciOiJIUzI1NiJ9...
Content-Type: application/json

{ "baja": 95, "media": 120, "alta": 155 }
```

Cambiar una tarifa **no altera el precio de las reservas ya hechas**, que lo guardan congelado (RF-27).

### Temporadas — `/api/v1/temporadas`

Hay tres temporadas fijas (baja, media y alta). Cada una abarca uno o varios **periodos** de fechas:

```json
{ "id": 3, "nivel": "ALTA", "nombre": "Temporada alta",
  "periodos": [ { "id": 14, "nivel": "ALTA", "fechaInicio": "2027-07-01", "fechaFin": "2027-08-31" } ] }
```

- `GET /temporadas` devuelve las tres con sus periodos; `GET /temporadas/periodos?desde=2027-01-01&hasta=2027-12-31` devuelve los periodos que tienen algún día en ese rango (ambos parámetros son opcionales).
- Para crear o modificar un periodo (`/temporadas/periodos`): `nivel` (la temporada), `fechaInicio` y `fechaFin` (incluidas), todos obligatorios.
- `fechaFin` anterior a `fechaInicio` → `422`. Dos periodos **no se pueden solapar** → `409` indicando con cuál choca.
- Los días que no cubre ningún periodo no tienen precio: la disponibilidad de esas fechas devuelve `422`.

### Suplementos — `/api/v1/suplementos`

Regímenes de habitación y servicios de sala (O-2).

```json
{ "id": 2, "ambito": "HABITACION", "nombre": "Alojamiento y desayuno", "precio": 24.00, "unidad": "NOCHE" }
```

- `GET /suplementos?ambito=SALA` filtra por ámbito.
- Para crear o modificar: `ambito` (`HABITACION`/`SALA`), `nombre` (único en su ámbito), `precio` (≥ 0) y `unidad` (`NOCHE`/`PERSONA`/`HORA`), todos obligatorios.
- Un suplemento usado en alguna reserva no se puede borrar ni cambiar de ámbito (`409`). Cambiar su precio no afecta a las reservas hechas.

### Instalaciones — `/api/v1/instalaciones`

Zonas del hotel que se muestran en el escaparate (RF-29), en el orden de `orden`.

```json
{
  "id": 2,
  "nombre": "Restaurante Imperial",
  "descripcion": "Desayuno buffet para clientes alojados; carta y menús abiertos al público.",
  "horario": "Todos los días 7:30 – 23:00",
  "acceso": "PUBLICO",
  "orden": 2,
  "activa": true,
  "fotos": [ { "id": 45, "url": "/img/sin-foto.svg", "tipo": null, "tamanoBytes": null, "orden": 0, "principal": true } ]
}
```

- Para crear o modificar: `nombre` (obligatorio), `descripcion`, `horario`, `acceso` (por defecto `PUBLICO`), `orden` (por defecto 0) y `activa` (por defecto `true`).
- Para **ocultarla sin borrarla**, `PUT` con `"activa": false`. Las ocultas solo aparecen con `incluirOcultas=true` y token de personal. `DELETE` la borra definitivamente, con sus fotos.

### Fotos

Las fotos (O-1) se **suben como fichero** y se guardan en la base de datos. No se dan de alta indicando una URL.

| Operación | Ruta |
|---|---|
| Fotos de una habitación o sala | `GET` / `POST /espacios/{id}/fotos` |
| Fotos de una instalación | `GET` / `POST /instalaciones/{id}/fotos` |
| Ver la imagen (público) | `GET /fotos/{id}/imagen` |
| Cambiar orden o principal / borrar | `PUT` / `DELETE /fotos/{id}` |

**Subir** (`POST`, solo WEBMASTER): petición `multipart/form-data` con el fichero en el campo `fichero` y, opcionalmente, los campos `orden` (por defecto 0) y `principal` (`true`/`false`).

```bash
curl -X POST http://localhost:8080/api/v1/espacios/32/fotos \
  -H "Authorization: Bearer $TOKEN" \
  -F "fichero=@habitacion-401.jpg" -F "orden=1" -F "principal=true"
```

```json
{ "id": 53, "url": "/api/v1/fotos/53/imagen", "tipo": "image/jpeg", "tamanoBytes": 245113, "orden": 1, "principal": true }
```

- Solo se admiten imágenes **JPEG, PNG y WebP** de hasta **5 MB**. El tipo se comprueba por el contenido del fichero, no por su extensión ni por la cabecera que envía el cliente: otro tipo (incluido SVG) o un fichero vacío → `415`; más de 5 MB → `413`; sin el campo `fichero` → `400`.
- `GET /fotos/{id}/imagen` devuelve la imagen con su tipo y `Cache-Control: max-age=86400, public`. El campo `url` de las fotos subidas apunta ahí, así que se puede usar tal cual en `<img src>` (relativo al servidor del hotel).
- Las fotos provisionales de los datos de prueba (`/img/sin-foto.svg`) son imágenes estáticas de la web: tienen `url` pero `tipo` y `tamanoBytes` nulos, y no tienen `/imagen`.
- `PUT /fotos/{id}` con `{ "orden": 2, "principal": true }` cambia solo esos datos. Para cambiar la imagen, se borra la foto y se sube otra.
- Solo hay una foto principal por elemento: al marcar una, las demás dejan de serlo.

---

## 8. Contacto

Formulario de contacto del escaparate (RF-30). El mensaje se guarda en la base de datos con la fecha de envío y solo lo puede leer el webmaster.

### `POST /api/v1/contacto` — enviar un mensaje

Público (no requiere token). Cuerpo:

```json
{
  "nombre": "Ana Ruiz",
  "email": "ana.ruiz@example.com",
  "mensaje": "¿El aparcamiento se puede reservar junto con la habitación?",
  "privacidad": true
}
```

```json
{
  "id": 5,
  "nombre": "Ana Ruiz",
  "email": "ana.ruiz@example.com",
  "mensaje": "¿El aparcamiento se puede reservar junto con la habitación?",
  "enviadoEn": "2026-12-08T10:00:00Z"
}
```

- `nombre` (obligatorio, ≤ 100), `email` (obligatorio, formato válido, ≤ 160) y `mensaje` (obligatorio, ≤ 2000). Se quitan los espacios sobrantes del principio y del final.
- `privacidad` debe ser `true`: es la aceptación de la política de privacidad (RNF-08). Si falta o es `false` → `400` con el campo `privacidad` en `errores`.
- Responde `201 Created`.

### `GET /api/v1/contacto` — listar los mensajes

Solo token de **WEBMASTER** (🔒). Devuelve los mensajes del más reciente al más antiguo. Sin token → `401`; con un token que no sea de webmaster → `403`.

---

## 9. Reservas

Reserva web de **un único espacio** (RF-14), una habitación o una sala, con **pago en el hotel o con tarjeta** (CU-05). Hace falta una sesión (token de cualquier rol: recepción y el webmaster también pueden reservar, RNF-02) con la **cuenta activada** (RF-03, RF-40). Todos los precios llevan el IVA incluido.

Al reservar, la API vuelve a comprobar en la misma transacción que el espacio está libre, sin bloqueos ni reservas que se solapen (RF-01, RF-02, RF-15). Mientras comprueba, bloquea las filas de esos espacios, así que dos peticiones simultáneas no pueden quedarse el mismo espacio. Además, la base de datos impide los solapes con una restricción.

### `POST /api/v1/reservas` — reservar

**Habitación**: se pide un **tipo** de habitación y la API asigna una habitación libre de ese tipo con plazas suficientes, empezando por la más pequeña.

```json
{
  "tipoHabitacionId": 2,
  "entrada": "2027-06-29",
  "salida": "2027-07-02",
  "personas": 2,
  "suplementos": [2]
}
```

**Sala**: por horas completas o por el día completo (`"diaCompleto": true`, que se cobra como 8 horas, RF-17).

```json
{
  "salaId": 30,
  "fecha": "2027-07-10",
  "horaInicio": "09:00",
  "horaFin": "13:00",
  "personas": 20,
  "suplementos": [6]
}
```

| Campo | Obligatorio | Descripción |
|---|:-:|---|
| `tipoHabitacionId` o `salaId` | uno de los dos | Lo que se reserva; si faltan los dos o vienen los dos → `400` (campo `espacio`) |
| `entrada`, `salida` | habitación | Días de entrada (desde las 15:00) y salida (hasta las 12:00), como en la disponibilidad |
| `fecha` | sala | Día de uso |
| `horaInicio`, `horaFin` / `diaCompleto` | sala | Franja de horas en punto o el día completo |
| `personas` | ✔ | Huéspedes o asistentes (1–500) |
| `suplementos` | — | Ids de los suplementos. En una habitación, como mucho un régimen; en una sala, solo los servicios que ofrece (RF-41) |
| `metodoPago` | — | `EN_HOTEL` (por defecto) o `TARJETA_TPVV`: ver [Pago con tarjeta](#pago-con-tarjeta-tpvv) |

La cantidad de cada suplemento la calcula la API según su unidad: `NOCHE` → noches de la estancia, `PERSONA` → personas, `HORA` → horas de la sala.

Respuesta `201 Created`, con la cabecera `Location: /api/v1/reservas/{localizador}`:

```json
{
  "localizador": "IMP-2612-7KQ4ZP",
  "estado": "CONFIRMADA",
  "origen": "WEB",
  "espacio": { "tipo": "HABITACION", "id": 11, "nombre": "Habitación 102", "tipoHabitacionId": 2, "tipoHabitacion": "Doble superior" },
  "inicio": "2027-06-29T15:00:00+02:00",
  "fin": "2027-07-02T12:00:00+02:00",
  "noches": 3,
  "horas": null,
  "diaCompleto": null,
  "personas": 2,
  "precioEspacio": 315.00,
  "suplementos": [
    { "id": 2, "nombre": "Alojamiento y desayuno", "unidad": "NOCHE", "cantidad": 3, "precioUnitario": 24.00, "importe": 72.00 }
  ],
  "total": 387.00,
  "pago": { "metodo": "EN_HOTEL", "estado": "PENDIENTE", "importe": 387.00, "pagado": 0.00, "pendiente": 387.00, "devuelto": 0.00, "enDevolucion": 0.00, "caducaEn": null },
  "cancelableHasta": "2027-06-27T15:00:00+02:00",
  "sePuedeCancelar": true,
  "creadaEn": "2026-12-08T11:00:00+01:00",
  "modificadaEn": null,
  "canceladaEn": null
}
```

- `precioEspacio` es la suma de cada noche a la tarifa de su temporada (RF-16), o las horas de la sala por la tarifa por hora. Coincide con el `precioTotal` de la búsqueda de disponibilidad.
- Los precios del espacio y de los suplementos quedan **congelados** en la reserva: cambiar después una tarifa no la altera (RF-27).
- `pago`: `metodo`, `estado` e `importe` son los del pago pendiente si lo hay y, si no, los del último. `pagado` (sin lo devuelto), `pendiente` y `devuelto` suman todos los pagos de la reserva. `enDevolucion` es lo que se está devolviendo a la tarjeta y el TPVV aún no ha completado. `caducaEn` es el límite para pagar con tarjeta, solo en las reservas `PENDIENTE_PAGO`.
- `cancelableHasta`: 48 horas antes de la entrada. Hasta entonces, el cliente puede cancelar desde la web (RF-22, CU-15).
- El cliente recibe un **correo de confirmación** con el localizador y el desglose (RF-24). En local se ve en Mailpit (<http://localhost:8025>); en la API publicada no hay servidor de correo y se escribe en el log.

| Código | Cuándo |
|---|---|
| `400` | Falta el espacio, las fechas o `personas`, o tienen un formato incorrecto |
| `401` | Sin sesión |
| `404` | No existe el tipo de habitación, la sala (o está desactivada) o algún suplemento |
| `409` | El espacio ya no está libre: está reservado o bloqueado en esas fechas u horas |
| `422` | Cuenta sin activar, fechas pasadas o salida no posterior a la entrada, más de 60 noches, franja no válida, más huéspedes que plazas o más asistentes que aforo (RF-20), suplemento no permitido o fechas sin temporada/tarifa |
| `503` | Se pide `TARJETA_TPVV` y el pago con tarjeta no está disponible |

### Pago con tarjeta (TPVV)

El cobro lo hace el TPVV virtual de otro grupo de la asignatura, **Pasa la Pasta** (PLP, grupo G05; [su documentación](https://pasalapasta.spaincentral.cloudapp.azure.com/docs.html)). La API y la web **nunca piden ni guardan datos de tarjeta** (RF-23). Ese TPVV no tiene página de pago ni forma de obtener el identificador de una tarjeta real, así que se elige una tarjeta de prueba y la API genera el identificador.

1. `GET /api/v1/pagos/tarjeta` (público) dice si se puede ofrecer: `{ "disponible": true, "simulado": false, "minutosParaPagar": 10 }`.
2. `POST /api/v1/reservas` con `"metodoPago": "TARJETA_TPVV"` deja la reserva en `PENDIENTE_PAGO` y retiene el espacio **10 minutos**, hasta `pago.caducaEn` (RF-15). Todavía no se envía ningún correo.
3. `POST /api/v1/reservas/{localizador}/pago` con `{ "tarjeta": "ACEPTADA" }` o `{ "tarjeta": "RECHAZADA" }` la cobra. Responde `200` con la reserva:
   - **Aceptada**: reserva `CONFIRMADA`, pago `PAGADO` y correo de confirmación (RF-24).
   - **Rechazada**: reserva todavía `PENDIENTE_PAGO` y pago `RECHAZADO`. Se puede repetir hasta que termine el plazo.

| Código | Cuándo |
|---|---|
| `400` | Falta `tarjeta` o no es uno de los dos valores |
| `404` | La reserva no existe o es de otro cliente |
| `409` | Ha terminado el plazo o la reserva no está pendiente de un pago con tarjeta |
| `503` | El TPVV no responde. Repetir la petición es seguro: **no se cobra dos veces** |

- **Sin pagar a tiempo**: una tarea revisa cada minuto los plazos, cancela el pago y la reserva y libera el espacio. Con `POST …/cancelar` se puede abandonar antes, sin límite de 48 horas.
- **Respuesta perdida**: cada intento lleva un número de factura propio (`IMP-2612-7KQ4ZP-1`, `-2`…), que el TPVV no deja repetir. Si se corta la conexión, la API pregunta por esa factura para saber si se cobró. Si el cobro llegó cuando la reserva ya estaba cancelada, se devuelve.
- **Devoluciones** (RF-25): al cancelar o abaratar una reserva pagada con tarjeta, la API pide la devolución al TPVV y la acepta como comercio. Mientras no termina, el importe está en `enDevolucion` y no en `devuelto`, y el pago sigue `PAGADO`. Si el TPVV falla, se reintenta cada minuto.
- **Recepción** no puede cobrar en el hotel una reserva `PENDIENTE_PAGO` (`409`).
- **Configuración**: `HOTEL_TPVV_USUARIO` y `HOTEL_TPVV_PASSWORD` (ver el [README](../README.md#pago-con-tarjeta-tpvv)). Sin ellas, en local se usa un TPVV simulado y en la API publicada no se ofrece el pago con tarjeta.

### `GET /api/v1/reservas/{localizador}` — consultar una reserva

Devuelve la reserva con el mismo formato. El cliente solo ve las suyas: la de otro cliente responde `404`, como si no existiera. Recepción y el webmaster ven cualquiera. El localizador no distingue mayúsculas.

### `POST /api/v1/reservas/{localizador}/cancelar` — cancelar

Sin cuerpo. Pasa la reserva a `CANCELADA`, guarda `canceladaEn` y `modificadaEn` (RF-26) y libera el espacio. El pago pendiente queda `CANCELADO` y el ya cobrado pasa a `REEMBOLSADO` (RF-25): se devuelve lo que quedaba cobrado, sin contar lo ya devuelto por cambios de fechas. Si se pagó con tarjeta, el pago pasa a `REEMBOLSADO` cuando el TPVV completa la devolución. Se envía un correo al cliente.

- El **cliente** puede cancelar hasta 48 h antes de la entrada. Después responde `422` («llama a recepción»).
- **Recepción y el webmaster** pueden cancelar siempre (CU-15).
- Si ya estaba cancelada → `409`. Si no existe o es de otro cliente → `404`.

---

## 10. Área de cliente

Para el usuario de la sesión (cualquier rol). Todas las rutas requieren token y solo tratan **sus** datos: la reserva de otro cliente responde `404`.

### Mis reservas — `/api/v1/mis-reservas`

| Método | Ruta | Descripción |
|---|---|---|
| `GET` | `/mis-reservas?localizador=` | Sus reservas separadas en `futuras` (no canceladas y sin terminar, incluida la estancia en curso), `pasadas` y `canceladas`. Con `localizador` se filtran las que lo contienen, sin distinguir mayúsculas (CU-16, RF-35) |
| `GET` | `/mis-reservas/{localizador}` | Una reserva, con el formato de la [sección 9](#9-reservas) |
| `PATCH` | `/mis-reservas/{localizador}?simular=` | Cambiar las fechas (CU-15) |
| `POST` | `/mis-reservas/{localizador}/cancelar` | Cancelar, con motivo opcional |
| `GET` | `/mis-reservas/{localizador}/justificante` | Justificante en PDF (`justificante-{localizador}.pdf`) |
| `GET` | `/mis-reservas/{localizador}/calendario` | Evento de calendario `.ics` (RFC 5545) para añadir la estancia a cualquier calendario. `409` si está cancelada |

**Cambiar las fechas.** Cuerpo: `{"entrada": "2027-06-30", "salida": "2027-07-03"}` en una habitación, o `{"fecha": "2027-07-11", "horaInicio": "10:00", "horaFin": "14:00"}` (o `"diaCompleto": true`) en una sala. Funciona así:

- La API comprueba que el espacio está libre en las fechas nuevas; la propia reserva no cuenta como ocupación.
- En una habitación se mantiene la misma si está libre; si no, se asigna otra del mismo tipo.
- El precio del espacio se recalcula con las tarifas vigentes. Los suplementos conservan su precio congelado y solo cambia su cantidad.
- El pago se ajusta al total nuevo (RF-25):
  - Si lo cobrado no llega, queda pendiente solo lo que falta. Si ya estaba todo pagado, se crea un pago `EN_HOTEL` pendiente por la diferencia.
  - Si lo cobrado supera el total nuevo, se devuelve lo que sobra por el mismo método, empezando por el cobro más reciente. El pago sigue `PAGADO` y lo devuelto se guarda aparte, con su fecha (tabla `devolucion`). En los pagos con tarjeta, la devolución se tramita en el TPVV ([Pago con tarjeta](#pago-con-tarjeta-tpvv)).
- `diferencia` es el cambio de precio; `aDevolver`, lo que se devuelve (0 si no se había pagado), y `pendiente`, lo que queda por pagar.
- Con `?simular=true` no se guarda nada: solo se devuelven los importes, para enseñarlos antes de confirmar.
- Se envía un correo al cliente, con la devolución o lo pendiente de pago.

```json
{
  "reserva": { "localizador": "IMP-2612-7KQ4ZP", "...": "la reserva ya cambiada (null si es una simulación)" },
  "aplicada": true,
  "totalAnterior": 387.00,
  "totalNuevo": 417.00,
  "diferencia": 30.00,
  "aDevolver": 0.00,
  "pendiente": 417.00,
  "inicio": "2027-06-30T15:00:00+02:00",
  "fin": "2027-07-03T12:00:00+02:00",
  "espacio": "Habitación 101"
}
```

**Cancelar.** Cuerpo opcional `{"motivo": "Cambio de planes"}` (≤ 300). Funciona igual que `POST /reservas/{localizador}/cancelar` y guarda además el motivo (`motivoCancelacion`).

**Plazo.** Cambiar las fechas o cancelar solo se puede hasta 48 h antes de la entrada; después responde `422` («llama a recepción»). Una reserva cancelada no se puede cambiar → `409`. Si las fechas nuevas no están libres → `409`. Si son pasadas, no válidas o iguales a las actuales → `422`.

### Perfil — `/api/v1/perfil`

| Método | Ruta | Descripción |
|---|---|---|
| `GET` | `/perfil` | Datos personales (RF-31) |
| `PATCH` | `/perfil` | Editar los datos y las ofertas (`aceptaBoletin`, RF-32) |
| `POST` | `/perfil/cambio-contrasena` | Enviar al correo un enlace para cambiar la contraseña → `202` |
| `GET` | `/perfil/sesiones` | Sesiones abiertas; `actual: true` marca la de la petición |
| `DELETE` | `/perfil/sesiones/{id}` | Cerrar una sesión → `204` (`404` si no es suya) |
| `DELETE` | `/perfil/sesiones` | Cerrar todas las demás sesiones → `204` (RF-31). Para cerrar también la actual: `POST /auth/logout` |
| `GET` | `/perfil/datos` | Descargar sus datos personales y todas sus reservas en JSON (`mis-datos-hotel-imperial.json`, RF-33) |
| `DELETE` | `/perfil` | Eliminar la cuenta (RF-34) → `204` |

**Editar.** Solo cambian los campos enviados:

- Se pueden enviar `nombre`, `apellidos`, `telefono`, `fechaNacimiento`, `nacionalidad`, `paisResidencia`, `codigoPostal`, `ciudad` y `aceptaBoletin`.
- Un dato opcional enviado vacío (`""`) se borra.
- `nombre` y `apellidos` no pueden quedar vacíos, el teléfono debe tener un formato válido y la fecha de nacimiento debe ser pasada (si no, `400`).
- El correo no se cambia desde el perfil.

**Cambiar la contraseña.** El enlace es de un solo uso y caduca en 15 minutos. Al elegir la contraseña nueva con él (`POST /auth/contrasena`, sección 3), se cierran **todas** las sesiones y hay que volver a iniciar sesión.

**Eliminar la cuenta.** Solo cuentas de cliente; el personal recibe `422`. Si tiene reservas pendientes (no canceladas y sin terminar), responde `409` con sus localizadores. Al eliminarla:

- se borran sus datos personales y su contraseña;
- la cuenta queda `DESACTIVADO`;
- se cierran sus sesiones;
- las reservas pasadas se conservan sin nombre.

---

## 10b. Recepción: reservas presenciales y bloqueos

Requiere rol **`RECEPCION`** o **`WEBMASTER`** (RNF-02).

### `POST /api/v1/recepcion/reservas` — crear reserva presencial o telefónica

Crea una reserva con `origen: "RECEPCION"` sobre un único espacio, reutilizando la comprobación de disponibilidad, fechas (RF-19), aforo (RF-20) y cálculo de precio congelado (RF-16, RF-17, RF-27).

- Busca al cliente en `cliente.email` o `cliente.telefono`: si existe reutiliza su cuenta sin duplicarla (`clienteNuevo: false`); si no existe, la crea en `PENDIENTE_ACTIVACION` (`clienteNuevo: true`) y envía el enlace de activación de un solo uso por correo (CU-06 a CU-08, RF-05).
- `enviarCorreo` (por defecto `true`) permite desmarcar el envío del correo de confirmación de reserva (RF-24).
- Responde `201` con `reserva`, `cliente`, `creadaPor` y `clienteNuevo`.

### `POST /api/v1/recepcion/bloqueos` — bloquear un espacio

Cuerpo `{"espacioId": 10, "desde": "2027-07-10T15:00:00+02:00", "hasta": "2027-07-12T12:00:00+02:00", "motivo": "Pintura"}`. Responde `201` con el bloqueo registrado y quién lo creó (CU-09, RF-07).

- Si existen reservas activas solapadas en ese periodo, responde `409 Conflict` incluyendo la lista `reservasAfectadas` (localizador, estado, inicio, fin y cliente).
- Un espacio bloqueado deja de aparecer como disponible y no se puede reservar.

### `DELETE /api/v1/recepcion/bloqueos/{id}` — desbloquear un espacio

Libera un bloqueo activo (`liberado_en = now()`) y devuelve el espacio a la disponibilidad (`204`, CU-10). Si no existe o ya estaba liberado, `404`.

### `GET /api/v1/recepcion/panel` — panel del día

Parámetro opcional `fecha` (`AAAA-MM-DD`, por defecto hoy). Devuelve `llegadas`, `salidas`, `ocupacion` (habitaciones y salas totales, ocupadas y bloqueadas) y los `bloqueos` activos de ese día (CU-21, RF-13).

### `GET /api/v1/recepcion/reservas` — buscador de reservas

Filtros combinables: `localizador`, `cliente` (nombre, apellidos o correo), `telefono`, `estado`, `entrada` (`AAAA-MM-DD`) y `tipo` (`HABITACION` o `SALA`). Devuelve cada reserva junto con `cliente`, `creadaPor`, `importePagado` e `importePendiente` (CU-21, RF-26, RF-36).

### `PATCH /api/v1/recepcion/reservas/{localizador}` y `POST /api/v1/recepcion/reservas/{localizador}/cancelar`

Modificación de fechas (admite `?simular=true`) y cancelación (cuerpo opcional `{"motivo": "…"}`) de cualquier reserva **sin límite de 48 horas**, recomprobando disponibilidad y enviando correo al cliente (CU-15, HU-19, RF-25).

### `GET /api/v1/recepcion/clientes` y `GET /api/v1/recepcion/clientes/alojados`

Directorio de clientes (filtro opcional `buscar`) y listado de clientes con reserva no cancelada en curso hoy, incluyendo sus reservas activas e `importePendienteTotal` (CU-22, RF-37).

### `GET /api/v1/recepcion/pagos/pendientes` y `POST /api/v1/recepcion/reservas/{localizador}/pagos`

Listado de reservas activas con importe pendiente y registro de cobros en el hotel (`metodo: EN_HOTEL`, `estado: PAGADO`). El cuerpo `{"importe": 240.00}` es opcional: si se omite, cobra todo lo pendiente (`201`, CU-22, RF-37).

---

## 10c. Informes del webmaster

Informes agregados (CU-12 a CU-14, RF-09, RF-38). Solo con token de **`WEBMASTER`**: sin token → `401`; con otro rol → `403`. Solo devuelven totales, nunca datos de clientes.

| Método | Ruta | Devuelve |
|---|---|---|
| `GET` | `/informes/resumen` | Indicadores del panel: ingresos, ocupación, reservas y uso de salas (RF-13) |
| `GET` | `/informes/reservas` | Reservas por estado, origen, tipo de espacio y día o mes (CU-12) |
| `GET` | `/informes/ocupacion` | Ocupación por día o mes, tipo de habitación y planta, y el día de más ocupación (CU-13) |
| `GET` | `/informes/ingresos` | Cobrado, devuelto y neto por mes y método de pago, comparado con el año anterior (CU-14) |
| `GET` | `/informes/salas` | Horas, uso e ingresos por sala y por día o mes (CU-14) |
| `GET` | `/informes/{tipo}/export` | Cualquiera de los anteriores en CSV o PDF |

**Filtros**, iguales en la consulta y en la exportación:

| Parámetro | Descripción |
|---|---|
| `desde`, `hasta` | Días incluidos, `AAAA-MM-DD`. Sin ninguno, el mes en curso completo; con uno solo, el otro es el principio o el final de su mes |
| `agrupacion` | `DIA` (por defecto) o `MES`: detalle de `porPeriodo`. No se aplica a `resumen` ni a `ingresos` |
| `formato` | Solo en `/export`, obligatorio: `csv` o `pdf` |

`desde` posterior a `hasta`, más de 366 días o años fuera de 2000–2100 → `422`. Fecha, agrupación o formato no válidos → `400`. Un `{tipo}` que no existe → `404`.

### Qué cuenta cada informe

Todos los días y meses son los de Europe/Madrid. Cada informe incluye además esta explicación en el campo `explicacion`.

- **Reservas**: las **hechas** (creadas) en el rango, con su estado actual. El total incluye las canceladas.
- **Ocupación**: noches ocupadas / noches disponibles.
  - Las disponibles son las habitaciones activas por cada noche, **descontando las bloqueadas** (RF-38).
  - Una habitación está bloqueada una noche si un bloqueo pisa cualquier momento entre las 15:00 y las 12:00 del día siguiente, igual que en la disponibilidad. Si se desbloquea antes de tiempo, el bloqueo cuenta solo hasta ese momento.
  - Solo ocupan las reservas `CONFIRMADA`; la noche del día de salida no cuenta.
  - Una habitación desactivada solo cuenta las noches en que estuvo ocupada.
- **Ingresos**: lo cobrado en su fecha de pago menos lo devuelto en la fecha de la cancelación o del cambio de fechas. Un pago `REEMBOLSADO` suma cuando se cobró y resta cuando se devolvió; las devoluciones parciales restan en su propia fecha y no se cuentan otra vez al cancelar. Lo que el TPVV aún no ha devuelto no resta. `PENDIENTE`, `RECHAZADO` y `CANCELADO` no cuentan.
- **Salas**: reservas `CONFIRMADA` que se usan en el rango.
  - Cada sala ofrece 8 horas al día (las mismas que se cobran por el día completo, RF-17), menos las bloqueadas. Las horas que pasen de 8 en un día no suben el porcentaje.
  - Los `ingresos` son lo ya pagado de esas reservas, sea cual sea la fecha de pago, así que no tienen por qué coincidir con el informe de ingresos.

### Ejemplo

```http
GET /api/v1/informes/ocupacion?desde=2026-11-01&hasta=2026-11-30&agrupacion=MES
Authorization: Bearer eyJhbGciOiJIUzI1NiJ9...
```

```json
{
  "desde": "2026-11-01",
  "hasta": "2026-11-30",
  "explicacion": "Ocupación = noches ocupadas / noches disponibles. Las disponibles son…",
  "total": { "nombre": "Total", "nochesTotales": 1200, "nochesBloqueadas": 60,
             "nochesDisponibles": 1140, "nochesOcupadas": 844, "ocupacion": 74.0 },
  "diaMaximo": { "nombre": "2026-11-14", "nochesTotales": 40, "nochesBloqueadas": 2,
                 "nochesDisponibles": 38, "nochesOcupadas": 37, "ocupacion": 97.4 },
  "porPeriodo": [ { "nombre": "2026-11", "...": "como total" } ],
  "porTipo": [ { "nombre": "Doble vista mar", "...": "como total" } ],
  "porPlanta": [ { "nombre": "Planta 1", "...": "como total" } ]
}
```

Los porcentajes llevan un decimal. Para comparar con el periodo anterior en el panel («▲ 12 % vs octubre»), se pide el resumen también con las fechas de ese periodo.

### Exportación

`GET /api/v1/informes/ingresos/export?formato=pdf&desde=2026-01-01&hasta=2026-12-31` descarga `informe-ingresos-2026-01-01-a-2026-12-31.pdf` (`Content-Disposition: attachment`).

- **CSV** (`text/csv;charset=UTF-8`): pensado para abrirse en una hoja de cálculo en español, con BOM, separado por `;` y con coma decimal. Las tablas del informe van una detrás de otra, separadas por una línea en blanco.
- **PDF** (`application/pdf`): las mismas tablas, con la fecha en que se generó.

---

## 10d. Usuarios

Mantenimiento de las cuentas (CU-11, RF-08, RF-28). Solo con token de **`WEBMASTER`**: sin token → `401`; con otro rol → `403`. Ninguna respuesta incluye contraseñas, sus hashes ni los enlaces enviados.

| Método | Ruta | Qué hace | Respuesta |
|---|---|---|---|
| `GET` | `/usuarios` | Lista por apellidos y nombre | `200` |
| `GET` | `/usuarios/{id}` | Un usuario | `200` · `404` |
| `POST` | `/usuarios` | Da de alta personal o clientes y envía el enlace de activación (24 h) | `201` con `Location` · `409` si el correo ya existe |
| `PUT` | `/usuarios/{id}` | Cambia los datos y el rol | `200` · `404` · `409` · `422` |
| `PATCH` | `/usuarios/{id}/estado` | Activa o desactiva | `200` · `404` · `409` · `422` |
| `POST` | `/usuarios/{id}/enlace` | Envía un enlace nuevo; el anterior deja de valer | `202` · `404` · `422` |
| `DELETE` | `/usuarios/{id}` | Borra la cuenta, si nunca ha tenido reservas ni bloqueos | `204` · `404` · `409` |

**Filtros** del listado, opcionales y combinables: `rol` (`CLIENTE`, `RECEPCION`, `WEBMASTER`), `estado` (`ACTIVO`, `PENDIENTE_ACTIVACION`, `DESACTIVADO`) y `buscar` (palabras del nombre, los apellidos o el correo, sin distinguir mayúsculas ni tildes). Un rol o estado que no existe → `400`.

### Crear y modificar

```http
POST /api/v1/usuarios
Authorization: Bearer eyJhbGciOiJIUzI1NiJ9...
Content-Type: application/json

{ "nombre": "Nuria", "apellidos": "Campos Vera", "email": "nuria.campos@hotelimperial.example",
  "telefono": "+34 612 345 678", "rol": "RECEPCION" }
```

```json
{
  "id": 12, "nombre": "Nuria", "apellidos": "Campos Vera",
  "email": "nuria.campos@hotelimperial.example", "telefono": "+34 612 345 678",
  "fechaNacimiento": null, "nacionalidad": null, "paisResidencia": null, "codigoPostal": null, "ciudad": null,
  "rol": "RECEPCION", "estado": "PENDIENTE_ACTIVACION", "emailConfirmado": false, "eliminado": false,
  "creadoEn": "2026-12-21T21:30:00Z"
}
```

- `nombre`, `apellidos`, `email` y `rol` son obligatorios. `telefono`, `fechaNacimiento`, `nacionalidad`, `paisResidencia`, `codigoPostal` y `ciudad` son opcionales: en el `PUT`, si se omiten **no cambian**, y un texto vacío (`""`) borra el dato.
- **Cambiar el rol** cierra las sesiones del usuario: el rol va en el token, así que tiene que volver a entrar.
- **Cambiar el correo** lo deja sin confirmar y anula los enlaces enviados al anterior. Si la cuenta estaba pendiente de activar, se envía el enlace al correo nuevo.

### Activar y desactivar

El cuerpo es `{"estado": "DESACTIVADO"}` o `{"estado": "ACTIVO"}`; otro valor → `400` o `422`.

- **Desactivar** cierra sus sesiones, anula sus enlaces e impide iniciar sesión. Sus datos y reservas se conservan.
- **Activar** una cuenta desactivada le devuelve el acceso con su contraseña. Si nunca llegó a elegirla, queda en `PENDIENTE_ACTIVACION` y hay que enviarle el enlace.
- Una cuenta `PENDIENTE_ACTIVACION` no se activa a mano (`422`): se activa al elegir la contraseña con el enlace.

### Enlace

Según el estado, `POST /usuarios/{id}/enlace` envía el de activación (24 h) o el de cambio de contraseña (15 min). A una cuenta desactivada no se le envía (`422`).

### Límites

- Un webmaster no puede desactivarse, borrarse ni quitarse el rol a sí mismo (`409`), y siempre tiene que quedar otro webmaster activo (`409`).
- Las cuentas que eliminó su propio titular (RF-34) aparecen con `eliminado: true`: ya no tienen datos personales y no se pueden modificar ni activar (`422`).
- En la API publicada, la cuenta configurada en `HOTEL_WEBMASTER_EMAIL` vuelve a quedar activa y con rol de webmaster cada vez que arranca.

---

## 11. Reglas de negocio que aplica la API

| Requisito | Cómo lo aplica la API |
|---|---|
| RF-01, RF-02, RF-15 | La disponibilidad descarta bloqueos activos, reservas confirmadas y retenciones de pago vigentes; al reservar se vuelve a comprobar con el espacio bloqueado |
| RF-03, RF-40 | Para reservar hace falta sesión y la cuenta activada |
| RF-14 | Cada reserva es de un único espacio; en una habitación, la API asigna una del tipo pedido |
| RF-04 | Filtros de habitaciones (plazas, vistas, planta, precio máximo) y de salas (aforo, equipamiento) |
| RF-08, RNF-04 | Mantenimiento solo con token de WEBMASTER; lectura pública |
| RF-11 | Crear un tipo de habitación o una sala exige sus tres tarifas; la habitación se cobra al precio de su tipo |
| RF-12 | El catálogo y la disponibilidad se leen sin token |
| RF-16 | Cada noche se cobra a la tarifa del tipo de habitación en la temporada de su fecha (`desglose`) |
| RF-17 | Sala por día completo = 8 × tarifa por hora |
| RF-19 | No se admiten fechas pasadas ni una salida anterior o igual a la entrada |
| RF-20 | Solo salas con aforo suficiente para los asistentes; reservar por encima del aforo → `422` |
| RF-22 | La reserva devuelve el desglose (espacio y suplementos, IVA incluido) y `cancelableHasta` |
| RF-15, RF-23 | Con tarjeta, el espacio se retiene 10 minutos; el cobro lo hace el TPVV y la API nunca recibe datos de tarjeta |
| RF-24 | Localizador único (`IMP-AAMM-XXXXXX`) y correo de confirmación |
| RF-25, CU-15 | Cancelar libera el espacio, anula o reembolsa el pago y avisa por correo; cambiar las fechas recomprueba la disponibilidad, muestra la diferencia de precio y devuelve lo cobrado de más o deja pendiente lo que falta. El cliente, solo hasta 48 h antes |
| RF-05, CU-06 | Recepción busca al cliente por correo/teléfono y reutiliza su cuenta; si es nuevo la crea pendiente y envía enlace |
| RF-07, CU-09 | Los bloqueos impiden reservar el espacio y se rechazan con `409` (`reservasAfectadas`) si hay reservas activas solapadas |
| RF-26 | Se guardan el origen (`WEB` o `RECEPCION`), quién la creó y cuándo se creó, modificó o canceló |
| RF-06, CU-17 | La contraseña se elige con un enlace de un solo uso y con caducidad; nunca se envía por correo |
| RF-21, RNF-08 | El registro exige todos los datos personales y aceptar la política de privacidad; crea la cuenta en `PENDIENTE_ACTIVACION` |
| RF-39, RF-42 | Tras registrarse durante una reserva, la web detecta la activación e inicia la sesión con el identificador del registro |
| RF-27 | Cambiar tarifas o suplementos no altera las reservas hechas: sus precios quedan congelados |
| RF-28 | Una habitación o sala con reservas o bloqueos se desactiva en vez de borrarse; un usuario con ellos no se borra (`409`) y hay que desactivarlo |
| RF-31, RF-32 | El cliente edita su perfil y las ofertas, cambia la contraseña por enlace y cierra sus sesiones |
| RF-33, RF-34 | Descarga de sus datos en JSON; eliminar la cuenta solo sin reservas pendientes, conservando las pasadas sin nombre |
| RF-35, CU-16 | Mis reservas por estado, búsqueda por localizador, justificante PDF y evento `.ics` |
| RF-29 | Las instalaciones se ocultan con `activa: false` sin borrarlas |
| RF-30 | El formulario de contacto es público; los mensajes solo los lee el WEBMASTER |
| RF-41 | Una sala solo ofrece suplementos de ámbito `SALA`, y al reservarla solo se pueden elegir los suyos |
| RF-36, RF-37 | Recepción busca reservas con filtros combinados, consulta clientes alojados y registra cobros en el hotel |
| RF-09, RF-38 | Informes solo para el WEBMASTER, por rango de fechas, exportables en CSV o PDF y sin datos personales; la ocupación descuenta las habitaciones bloqueadas |
| RNF-02 | WEBMASTER > RECEPCION > CLIENTE: cada rol tiene los permisos de los inferiores |
| RNF-07 | Error de acceso genérico y respuestas neutras en registro, reenvío y recuperación, exista o no el correo |
| RNF-09 | Errores con el campo y el motivo, en formato RFC 9457 |

---

## 12. Mantener esta documentación

La especificación se genera desde el código con **springdoc-openapi**, a partir de las anotaciones de los controladores y DTO (`@Operation`, `@Schema`…), en dos grupos (`OpenApiConfig`):

- **interoperacion**: solo los `GET` públicos que necesitan otras aplicaciones. Es la que se publica a los demás grupos, junto con [API-interoperacion.md](API-interoperacion.md).
- **completa**: todos los endpoints.

Para regenerar los ficheros tras cambiar la API, con el backend arrancado con `HOTEL_URL_PUBLICA=https://hotel-imperial-api.onrender.com` (si no, se pierde la URL publicada):

```bash
curl -o docs/api/openapi.yaml http://localhost:8080/v3/api-docs.yaml/completa
curl -o docs/api/openapi-interoperacion.yaml http://localhost:8080/v3/api-docs.yaml/interoperacion
```

| Recurso | URL (backend en local) |
|---|---|
| Swagger UI | http://localhost:8080/swagger-ui.html |
| OpenAPI en JSON | http://localhost:8080/v3/api-docs/completa · `/v3/api-docs/interoperacion` |
| OpenAPI en YAML | http://localhost:8080/v3/api-docs.yaml/completa · `/v3/api-docs.yaml/interoperacion` |

Si se añade un endpoint que deban usar otros grupos, hay que incluir su ruta en `RUTAS_INTEROPERACION` y documentarlo en [API-interoperacion.md](API-interoperacion.md).

Configuración relacionada (`backend/src/main/resources/application.properties`):

| Propiedad | Variable de entorno | Por defecto |
|---|---|---|
| `hotel.jwt.secreto` | `HOTEL_JWT_SECRETO` | Clave de desarrollo. **Cambiarla en producción** (mínimo 32 caracteres) |
| `hotel.sesion.duracion` | `HOTEL_SESION_DURACION` | `PT8H`: duración máxima de una sesión sin «Recordarme» |
| `hotel.sesion.inactividad-maxima` | `HOTEL_SESION_INACTIVIDAD` | `PT30M`: sin «Recordarme», se cierra tras este tiempo sin actividad |
| `hotel.sesion.duracion-recordar` | `HOTEL_SESION_DURACION_RECORDAR` | `P30D`: duración con «Recordarme» |
