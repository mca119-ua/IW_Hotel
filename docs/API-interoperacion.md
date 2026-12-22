# API del Hotel Imperial — guía de interoperación

API de solo lectura para que otras aplicaciones muestren el catálogo del Hotel Imperial y busquen **habitaciones y salas de conferencias libres con su precio**.

## Contacto

**Mario Cano** (grupo 4, Ingeniería Web) · [mca119@alu.ua.es](mailto:mca119@alu.ua.es) · +34 651 496 950

Escribidnos para pedir acceso a otros datos, avisar de un error o acordar cambios.

## Lo esencial

| | |
|---|---|
| URL base | `https://hotel-imperial-api.onrender.com/api/v1` |
| Probarla en el navegador | Swagger UI en <https://hotel-imperial-api.onrender.com/swagger-ui.html> («Try it out» en cada operación) |
| Primera petición | El servidor se duerme tras 15 minutos sin uso: si tarda, la primera respuesta puede llegar en **alrededor de un minuto**; las siguientes son inmediatas |
| Autenticación | **Ninguna.** Todas las operaciones de esta guía son `GET` públicos: sin token ni clave |
| CORS | Abierto a cualquier origen: se puede llamar desde el navegador de vuestra web |
| Formato | JSON en UTF-8. Errores en `application/problem+json` (RFC 9457) |
| Fechas | ISO 8601: días `AAAA-MM-DD`, horas `HH:mm`. Zona horaria del hotel: Europe/Madrid |
| Precios | Euros, IVA incluido, 2 decimales |
| Especificación OpenAPI 3 | [`api/openapi-interoperacion.yaml`](api/openapi-interoperacion.yaml) (se puede abrir en <https://editor.swagger.io>) |

## Cómo usarla

El caso típico es **buscar disponibilidad para unas fechas y mostrar los resultados**:

1. **Buscar** con `GET /disponibilidad/habitaciones` o `GET /disponibilidad/salas`. Cada resultado ya trae todo lo necesario para mostrarlo: nombre, descripción, capacidad, precio total, desglose y foto.
2. **Mostrar las fotos** anteponiendo la dirección del servidor a su campo `url` (por ejemplo, `https://hotel-imperial-api.onrender.com` + `/api/v1/fotos/53/imagen`). Se puede usar directamente en `<img src>`.
3. **Opcional**: consultar el catálogo completo (tipos de habitación, salas, tarifas, suplementos y temporadas) para montar filtros o fichas.

**Cómo se calcula el precio**: depende del **tipo de habitación** (o de la sala) y de la **temporada** (baja, media o alta). Cada noche se cobra a la tarifa del tipo en la temporada de esa fecha; las salas, por horas a la tarifa de la sala.

```js
// Ejemplo desde el navegador
const r = await fetch('https://hotel-imperial-api.onrender.com/api/v1/disponibilidad/habitaciones'
  + '?entrada=2027-06-29&salida=2027-07-02&huespedes=2');
const datos = await r.json();
if (!r.ok) throw new Error(datos.detail);          // los errores traen el motivo en "detail"
datos.resultados.forEach(o => console.log(o.tipo.nombre, o.precioTotal));
```

**Reservar no se hace por la API.** El cliente reserva en la web del hotel con su cuenta.

## Endpoints

Todas las rutas cuelgan de `/api/v1`.

| Ruta | Para qué |
|---|---|
| [`GET /disponibilidad/habitaciones`](#buscar-habitaciones-libres) | Tipos de habitación libres entre dos fechas, con precio |
| [`GET /disponibilidad/salas`](#buscar-salas-libres) | Salas libres en una franja horaria o un día completo, con precio |
| `GET /tipos-habitacion` · `/tipos-habitacion/{id}` | Tipos de habitación (lo que se reserva), con su precio por noche en cada temporada (`tarifas`) |
| `GET /habitaciones` · `/habitaciones/{id}` | Habitaciones concretas, con su tipo y fotos. Filtros: `tipoId`, `planta`, `plazasMin`, `vistas` |
| `GET /salas` · `/salas/{id}` | Salas, con aforo, equipamiento, servicios, tarifas y fotos. Filtros: `aforoMin`, `equipamiento` |
| `GET /suplementos` · `/suplementos/{id}` | Régimen de las habitaciones y servicios de las salas, con su precio. Filtro: `ambito` (`HABITACION` o `SALA`) |
| `GET /tarifas` | Todas las tarifas: precio de cada tipo de habitación (por noche) y sala (por hora) en cada temporada |
| `GET /temporadas` · `/temporadas/{id}` | Temporadas baja, media y alta, con sus periodos de fechas |
| `GET /temporadas/periodos` | Periodos de temporada ordenados por fecha. Filtros: `desde`, `hasta` |
| `GET /fotos/{id}/imagen` | Imagen de una foto (JPEG, PNG o WebP) |

### Buscar habitaciones libres

`GET /disponibilidad/habitaciones?entrada=2027-06-29&salida=2027-07-02&huespedes=2`

| Parámetro | | Descripción |
|---|:-:|---|
| `entrada` | obligatorio | Día de entrada (desde las 15:00). No puede ser pasado |
| `salida` | obligatorio | Día de salida (hasta las 12:00). Posterior a la entrada, máximo 60 noches |
| `huespedes` | | 1 a 20; por defecto 1 |
| `tipoId`, `vistas`, `planta` | | Filtros opcionales (`vistas`: `Mar`, `Jardín`, `Terraza`…) |
| `precioMax` | | Precio medio por noche máximo |

Devuelve un resultado por **tipo de habitación** con alguna habitación libre, ordenados por precio. El número concreto de habitación se asigna al reservar.

```json
{
  "entrada": "2027-06-29", "salida": "2027-07-02", "noches": 3, "huespedes": 2,
  "resultados": [
    {
      "tipo": { "id": 3, "nombre": "Doble vista mar", "descripcion": "Habitación con cama king, balcón y vistas al mar.",
                "tarifas": { "baja": 95.00, "media": 120.00, "alta": 155.00 } },
      "plazas": 2, "vistas": "Mar", "superficieM2": 28,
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

Cada noche se cobra a la tarifa del tipo de habitación en la temporada de su fecha (`desglose`); la noche del día de salida no se cobra. El precio no incluye el régimen (desayuno, media pensión…): sus precios por noche están en `GET /suplementos?ambito=HABITACION`.

### Buscar salas libres

`GET /disponibilidad/salas?fecha=2027-03-10&horaInicio=09:00&horaFin=13:00&asistentes=30`
`GET /disponibilidad/salas?fecha=2027-03-10&diaCompleto=true&asistentes=100`

| Parámetro | | Descripción |
|---|:-:|---|
| `fecha` | obligatorio | Día. No puede ser pasado |
| `horaInicio`, `horaFin` | si no es día completo | Horas en punto (`09:00`, `13:00`) |
| `diaCompleto` | | `true` para todo el día; se cobra como 8 horas. No disponible para hoy |
| `asistentes` | | Por defecto 1. Solo salas con aforo suficiente |
| `equipamiento` | | Repetible (`&equipamiento=Proyector&equipamiento=Wifi`); la sala debe tenerlo todo |

```json
{
  "fecha": "2027-03-10", "horaInicio": "09:00", "horaFin": "13:00", "diaCompleto": false,
  "horasFacturadas": 4, "asistentes": 30,
  "resultados": [
    {
      "sala": {
        "id": 43, "nombre": "Sala Poniente", "aforo": 60,
        "descripcion": "Sala luminosa para reuniones y formación, con proyector y pizarra.",
        "superficieM2": 90, "activa": true,
        "equipamiento": ["Climatización", "Pizarra", "Proyector"],
        "servicios": [ { "id": 6, "ambito": "SALA", "nombre": "Con cátering", "precio": 12.00, "unidad": "PERSONA" } ],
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

El precio no incluye los servicios de la sala (cátering, asistentes), que vienen en `sala.servicios` con su precio y unidad.

### Fotos

Las habitaciones y salas traen sus fotos en el campo `fotos` (la principal tiene `"principal": true`). El campo `url` es una ruta en el servidor del hotel:

- `/api/v1/fotos/{id}/imagen`: foto subida por el hotel. Devuelve la imagen con su tipo (`image/jpeg`, `image/png` o `image/webp`) y se puede guardar en caché un día.
- Otras rutas, como `/img/sin-foto.svg`: imagen provisional de la web del hotel.

## Errores

Si algo falla, la respuesta tiene el código HTTP adecuado y un cuerpo con el motivo en `detail`:

```json
{ "title": "Regla de negocio incumplida", "status": 422,
  "detail": "La fecha de salida debe ser posterior a la de entrada." }
```

| Código | Cuándo |
|---|---|
| `400` | Falta un parámetro obligatorio o tiene un formato incorrecto (p. ej. `01/02/2027` en vez de `2027-02-01`). En `errores` se indica cuál |
| `404` | El elemento no existe |
| `422` | Fechas u horas pasadas, salida no posterior a la entrada, más de 60 noches, horas que no son en punto o fechas para las que el hotel aún no ha fijado temporada |

## Tened en cuenta

- Los **`id`** son estables, pero no deben ponerse fijos en el código: obtenedlos de las propias respuestas.
- Los **precios** son orientativos hasta que se confirma la reserva en la web del hotel: el hotel puede cambiar tarifas y disponibilidad en cualquier momento.
- La API está en la **versión 1** (`/api/v1`). Si hubiera cambios que afectaran a quien la usa, os avisaríamos antes.

## Otras APIs que usa el hotel

En sentido contrario, el hotel es cliente del **TPVV virtual de Pasa la Pasta** (grupo G05), con el que cobra los pagos con tarjeta y hace las devoluciones. Su API la documenta ese grupo en [su página](https://pasalapasta.spaincentral.cloudapp.azure.com/docs.html); cómo la usamos está en el apartado [Pago con tarjeta (TPVV)](API.md#pago-con-tarjeta-tpvv) de la documentación completa. Las credenciales del comercio no se publican.
