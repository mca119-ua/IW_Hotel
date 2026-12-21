# Diagramas — Hotel Imperial (Grupo 4)

Fuentes: [Especificacion.md](Especificacion.md), los mockups 1–5 y las respuestas del profesor.
Los diagramas están hechos en Mermaid y se muestran como imágenes ([diagramas/](diagramas/)). Debajo de cada una está su código, plegado. Las imágenes están generadas con Mermaid en tema oscuro, salvo la del diagrama de datos, que tiene un diseño propio (ver sección 1). Si se cambia un código, hay que actualizar también su imagen. Los scripts de la BD son las migraciones Flyway de [db/migration](../backend/src/main/resources/db/migration): V1 (esquema inicial), V2 (sesiones y datos de las salas), V3 (fotos subidas), V4 (tarifas por tipo de habitación y temporada, pagos que caducan y sin historial de reservas), V5 (motivo de cancelación), V6 (espera de activación del registro), V7 (devoluciones parciales) y V8 (pagos con TPVV).

Contenido:
1. Diagrama de datos (entidad-relación)
2. Decisiones del modelo
3. Diagramas de estados (reserva y pago)
4. Diagramas de secuencia (reserva web y reserva en recepción)
5. Arquitectura
6. Decisiones tomadas

---

## 1. Diagrama de datos (entidad-relación)

![Diagrama entidad-relación](diagramas/Diagrama-de-datos.png)

> La imagen (pendiente de añadir `ESPERA_ACTIVACION`, de la migración V6, `DEVOLUCION`, de la V7, y los campos de `PAGO` de la V8) muestra las mismas tablas, campos y relaciones que el código, con otro diseño, una leyenda, algunos comentarios y los valores de los enumerados en un recuadro aparte. Las notas de cada campo (por ejemplo, «10 min, solo PENDIENTE_PAGO») están en el código.

<details>
<summary>Código Mermaid</summary>

```text
erDiagram
    USUARIO ||--o{ RESERVA : "es cliente de"
    USUARIO ||--o{ RESERVA : "crea"
    USUARIO ||--o{ TOKEN_ACCESO : "recibe"
    USUARIO ||--o{ SESION : "abre"
    USUARIO |o--o{ ESPERA_ACTIVACION : "espera"
    USUARIO ||--o{ BLOQUEO : "crea"

    ESPACIO ||--o| HABITACION : "es una"
    ESPACIO ||--o| SALA : "es una"
    ESPACIO ||--o{ BLOQUEO : "puede tener"
    ESPACIO ||--o{ RESERVA : "se reserva en"
    ESPACIO |o--o{ FOTO : "tiene"

    INSTALACION |o--o{ FOTO : "tiene"
    FOTO ||--o| FOTO_CONTENIDO : "contiene"
    TIPO_HABITACION ||--o{ HABITACION : "clasifica"
    TIPO_HABITACION |o--o{ TARIFA : "tiene"
    SALA |o--o{ TARIFA : "tiene"
    TEMPORADA ||--o{ TARIFA : "fija el precio de"
    TEMPORADA ||--o{ TEMPORADA_PERIODO : "abarca"
    SALA ||--o{ SALA_EQUIPAMIENTO : "dispone de"
    SALA ||--o{ SALA_SUPLEMENTO : "ofrece"
    SUPLEMENTO ||--o{ SALA_SUPLEMENTO : "se ofrece en"

    RESERVA ||--o{ RESERVA_SUPLEMENTO : "incluye"
    SUPLEMENTO ||--o{ RESERVA_SUPLEMENTO : "se aplica en"
    RESERVA ||--o{ PAGO : "tiene"
    PAGO ||--o{ DEVOLUCION : "se devuelve en parte"

    USUARIO {
        bigint id PK
        string nombre
        string apellidos
        string email UK
        string telefono
        date fecha_nacimiento
        string nacionalidad
        string pais_residencia
        string codigo_postal
        string ciudad
        string password_hash "cifrada (RNF-01), nula hasta activar"
        enum rol "CLIENTE, RECEPCION, WEBMASTER"
        enum estado "PENDIENTE_ACTIVACION, ACTIVO, DESACTIVADO"
        boolean email_confirmado
        boolean acepta_boletin
        timestamp creado_en
    }
    TOKEN_ACCESO {
        bigint id PK
        bigint usuario_id FK
        string token_hash "se guarda solo el hash"
        enum tipo "ACTIVACION, RECUPERACION"
        timestamp caduca_en
        boolean usado
    }
    ESPERA_ACTIVACION {
        bigint id PK
        bigint usuario_id FK "nulo si el correo ya tenía cuenta"
        string identificador_hash UK "se guarda solo el hash"
        timestamp caduca_en "24 h"
        boolean usada
    }
    SESION {
        bigint id PK
        bigint usuario_id FK
        string token_hash UK "se guarda solo el hash"
        string dispositivo
        string ubicacion
        boolean recordar "recordarme 30 días"
        timestamp creada_en
        timestamp ultima_actividad
        timestamp caduca_en
        timestamp cerrada_en "nulo si sigue abierta"
    }
    ESPACIO {
        bigint id PK
        enum tipo "HABITACION, SALA"
        boolean activo
    }
    TIPO_HABITACION {
        bigint id PK
        string nombre UK
        string descripcion
    }
    HABITACION {
        bigint espacio_id PK, FK
        int numero UK
        int planta
        bigint tipo_id FK
        int plazas
        string vistas
        int superficie_m2
    }
    SALA {
        bigint espacio_id PK, FK
        string nombre UK
        int aforo
        string descripcion
        int superficie_m2
    }
    SALA_EQUIPAMIENTO {
        bigint sala_id PK, FK
        string nombre PK
    }
    SALA_SUPLEMENTO {
        bigint sala_id PK, FK
        bigint suplemento_id PK, FK
    }
    TEMPORADA {
        bigint id PK
        enum nivel UK "BAJA, MEDIA, ALTA"
        string nombre
    }
    TEMPORADA_PERIODO {
        bigint id PK
        bigint temporada_id FK
        date fecha_inicio
        date fecha_fin "los periodos no se solapan"
    }
    TARIFA {
        bigint id PK
        bigint temporada_id FK
        bigint tipo_habitacion_id FK "o bien sala_id"
        bigint sala_id FK "o bien tipo_habitacion_id"
        decimal precio "por noche (tipo de habitación) o por hora (sala)"
    }
    SUPLEMENTO {
        bigint id PK
        enum ambito "HABITACION, SALA"
        string nombre "régimen o servicio"
        decimal precio
        enum unidad "NOCHE, PERSONA, HORA"
    }
    INSTALACION {
        bigint id PK
        string nombre
        string descripcion
        string horario
        enum acceso "PUBLICO, SOLO_ALOJADOS"
        int orden
        boolean activa
    }
    FOTO {
        bigint id PK
        bigint espacio_id FK "o bien instalacion_id"
        bigint instalacion_id FK "o bien espacio_id"
        string url "solo imagen estática de la web; nula si es un fichero subido"
        string tipo_mime "solo fichero subido: image/jpeg, image/png o image/webp"
        int tamano_bytes "solo fichero subido"
        int orden
        boolean principal
    }
    FOTO_CONTENIDO {
        bigint foto_id PK, FK
        bytea datos "imagen subida (máx. 5 MB)"
    }
    BLOQUEO {
        bigint id PK
        bigint espacio_id FK
        timestamp desde
        timestamp hasta
        string motivo
        bigint creado_por FK
        timestamp creado_en
        timestamp liberado_en "nulo si sigue activo"
    }
    RESERVA {
        bigint id PK
        string localizador UK "IMP-2611-0042"
        bigint cliente_id FK
        bigint creada_por FK
        bigint espacio_id FK "un único espacio por reserva"
        enum origen "WEB, RECEPCION"
        enum estado "PENDIENTE_PAGO, CONFIRMADA, CANCELADA"
        timestamp inicio
        timestamp fin
        int huespedes_o_asistentes
        decimal precio_espacio "tarifa x unidades, congelado"
        decimal total "espacio + suplementos"
        timestamp retenida_hasta "10 min, solo PENDIENTE_PAGO"
        timestamp creada_en
        timestamp cancelada_en
        timestamp modificada_en "último cambio o cancelación"
        string motivo_cancelacion "opcional, CU-15"
    }
    RESERVA_SUPLEMENTO {
        bigint id PK
        bigint reserva_id FK
        bigint suplemento_id FK
        int cantidad "noches, personas u horas"
        decimal precio_unitario "congelado"
    }
    PAGO {
        bigint id PK
        bigint reserva_id FK
        enum metodo "TARJETA_TPVV, EN_HOTEL"
        enum estado "PENDIENTE, PAGADO, RECHAZADO, CANCELADO, REEMBOLSADO"
        decimal importe
        string referencia_tpvv "transacción aprobada"
        string factura_tpvv UK "la del último intento"
        int intentos_tpvv
        timestamp fecha
        timestamp caduca_en "solo tarjeta: fecha + 10 min"
    }
    DEVOLUCION {
        bigint id PK
        bigint pago_id FK
        decimal importe
        timestamp fecha
        boolean pendiente "falta que el TPVV la complete"
        string solicitud_tpvv
    }
    MENSAJE_CONTACTO {
        bigint id PK
        string nombre
        string email
        string mensaje
        timestamp enviado_en
    }
```

</details>

El precio depende del **tipo de habitación** (o de la sala) y de la **temporada**: cada `TARIFA` une una `TEMPORADA` con un `TIPO_HABITACION` o una `SALA`. Para saber el precio de una noche, se busca el `TEMPORADA_PERIODO` que contiene su fecha y se toma la tarifa de esa temporada para el tipo de la habitación. `MENSAJE_CONTACTO` no tiene línea porque es independiente. Una `FOTO` pertenece a un espacio o a una instalación, nunca a las dos.

---

## 2. Decisiones del modelo

| Decisión | Motivo |
|---|---|
| **Una reserva = un único espacio** (sin tabla de líneas) | Decisión del equipo, igual que el mockup 1 («no hay carrito»). `RESERVA` guarda directamente el espacio, las fechas y el precio. |
| **`ESPACIO` como supertipo de `HABITACION` y `SALA`** (clave compartida) | Habitaciones y salas son «todas reservables» y tienen fotos y bloqueos. `BLOQUEO`, `RESERVA` y `FOTO` apuntan a una sola tabla. |
| **Una sola tabla `USUARIO` con `rol`** | Los tres perfiles comparten login. El webmaster tiene los permisos de recepción y cliente (RNF-02), que se resuelven por rol. |
| **`TOKEN_ACCESO`: enlace en lugar de contraseña** | La cuenta nueva queda en `PENDIENTE_ACTIVACION` y el cliente elige su contraseña desde un enlace de un solo uso que caduca (15 min en el mockup de recuperación). No se envía ninguna contraseña (RNF-01). |
| **Cuenta activada para pasar de «Identificarse»** | Una cuenta en `PENDIENTE_ACTIVACION` no puede tener sesión. Al registrarse durante una reserva, la API devuelve un identificador aleatorio (`ESPERA_ACTIVACION`) con el que Angular consulta cada pocos segundos si la cuenta ha pasado a `ACTIVO` (correo confirmado y contraseña elegida). Entonces activa «Continuar con mi reserva», que canjea el identificador, una sola vez, por la sesión. Se devuelve siempre, también si el correo ya tenía cuenta, para no revelarlo (RNF-07). Funciona aunque el enlace se abra en otro dispositivo (RF-39, RF-40, RF-42). |
| **`SESION` como tabla** | El cliente ve sus sesiones abiertas y puede cerrar una o todas (RF-31); «recordarme» alarga la caducidad (RNF-06). Se guarda solo el hash. |
| **Equipamiento y servicios por sala** | `SALA_EQUIPAMIENTO` permite filtrar las salas (RF-04) y `SALA_SUPLEMENTO` indica qué servicios ofrece cada una (RF-41). |
| **`inicio` / `fin` como fecha-hora** | Habitaciones por noches (entrada 15:00, salida 12:00) y salas por horas o por día. Un mismo rango sirve para todo y para detectar solapes. |
| **Habitación concreta en la reserva** | El cliente elige tipo, pero la habitación se asigna automáticamente al reservar y se muestra (214, planta 2). |
| **Retención de 10 minutos en `PENDIENTE_PAGO`** | Una reserva pendiente de pago cuenta como ocupada hasta `retenida_hasta`, así nadie más puede reservar ese espacio. Si el pago se cancela o caduca, pasa a `CANCELADA` y el espacio queda libre. |
| **El pago con tarjeta caduca** (`PAGO.caduca_en`, estado `CANCELADO`) | Revisión del profesor: el pago se cancela si no se completa a tiempo. Al crearse tiene 10 minutos (`caduca_en`). Si pasa ese tiempo sin pagarse (pendiente o rechazado), una tarea programada lo pasa a `CANCELADO` y su reserva a `CANCELADA`, y el espacio queda libre (RF-15). |
| **Precios congelados** (`precio_espacio`, `precio_unitario`) | Cambiar una tarifa no altera las reservas ya hechas (aviso del mockup 5). |
| **`TARIFA` = tipo de habitación (o sala) × temporada** | Revisión del profesor: el precio depende del tipo de habitación y de la temporada, y la tarifa se relaciona con la temporada. Cada habitación se cobra al precio de su tipo (por noche) y cada sala al suyo (por hora). Es la matriz «tipo × temporada» del mockup 5: 4 tipos × 3 temporadas, más 3 tarifas por sala. |
| **`TEMPORADA` y `TEMPORADA_PERIODO`** | `TEMPORADA` son las tres temporadas (baja, media y alta), que tienen las tarifas. Sus fechas van en `TEMPORADA_PERIODO`, porque una temporada se repite varias veces al año (la media, tres). Así las tarifas se fijan una vez y valen todos los años; los periodos no se pueden solapar. |
| **Precio de cada noche según su temporada** | En una estancia que cruza temporadas se suma cada noche a la tarifa de su fecha (RF-16). Se guarda solo el total congelado. |
| **Sin historial de reservas** | Revisión del profesor: se quita `HISTORIAL_RESERVA`, porque las dos relaciones de `RESERVA` con `USUARIO` (`cliente_id`, «es cliente de», y `creada_por`, «crea») ya dan bastante información. La reserva guarda además su origen y cuándo se creó, se modificó por última vez y se canceló (`creada_en`, `modificada_en`, `cancelada_en`), sin otra relación con el usuario (RF-26). |
| **Sala por día completo = 8 × tarifa/hora** | Decisión del equipo (RF-17). Se calcula, no se guarda en ninguna columna. |
| **`SUPLEMENTO` único para régimen y servicios de sala** | Solo alojamiento / desayuno / media pensión / pensión completa (por noche) y solo sala / cátering (por persona) / asistentes (por hora) son el mismo concepto con ámbito distinto. |
| **`PAGO` separado de `RESERVA`** | Hay reintentos y pagos rechazados, y dos métodos: tarjeta mediante TPVV o pago en el hotel. |
| **Una factura por intento de cobro** (`PAGO.factura_tpvv`, V8) | El TPVV no deja repetir un número de factura, tampoco si se rechazó. La API lo guarda antes de cobrar: si se pierde la respuesta, pregunta por él y sabe si se cobró, sin cobrar dos veces (RF-15). |
| **Devoluciones con tarjeta en dos pasos** (`DEVOLUCION.pendiente`, V8) | La devolución se guarda con la cancelación o el cambio de fechas y después se tramita en el TPVV. Hasta que termina, el pago sigue `PAGADO` y no cuenta como devuelto; si el TPVV falla, se reintenta (RF-25). |
| **`DEVOLUCION` para devoluciones parciales y con tarjeta** (V7) | Si al cambiar las fechas baja el precio, se devuelve lo cobrado de más y el pago sigue `PAGADO`; aquí se guarda cuánto y cuándo, para los informes de ingresos. Al cancelar un pago en el hotel no hace falta: el pago pasa a `REEMBOLSADO` y se devuelve lo que quedaba (RF-25, CU-15). |
| **Fotos subidas como fichero y guardadas en la BD** (`FOTO_CONTENIDO`, V3) | El webmaster sube las imágenes (JPEG, PNG o WebP, hasta 5 MB) en lugar de indicar una URL. Guardarlas en PostgreSQL evita gestionar carpetas y volúmenes al desplegar, y la copia de la BD las incluye. Los bytes van en una tabla aparte para que los listados de fotos no los carguen. `FOTO` tiene o una `url` (imagen estática, como la provisional de los datos de prueba) o un fichero subido (`tipo_mime`), nunca ambos. |
| **`INSTALACION` como tabla** | El webmaster mantiene «todas las entidades» y el escaparate muestra zonas con foto, horario y a quién va dirigida (mockup 3). Los textos fijos y los datos de contacto del hotel no se guardan en BD: van en Angular. |
| **Desactivar en lugar de borrar** | Una habitación o un usuario con reservas no se elimina: se desactiva (mockup 5). |
| **Estado de habitación derivado** | «Disponible / bloqueada / ocupada» se calcula con `BLOQUEO` y `RESERVA`; no es una columna. |
| **Fecha límite de cancelación calculada** | Entrada − 48 h (a las 14:00 en el ejemplo). Recepción puede cancelar siempre. |
| **Interoperación solo con TPVV** | El pago con tarjeta usa el TPVV de otro grupo de la asignatura. No se implementa la interoperación con otros hoteles. |

### Cómo se cumplen las reglas de negocio

| Requisito | Dónde se garantiza |
|---|---|
| RF-02: Sin reservas solapadas | Restricción `EXCLUDE USING gist` en `reserva` (espacio + rango de fechas) para las reservas `PENDIENTE_PAGO` y `CONFIRMADA`. Funciona aunque dos clientes pulsen a la vez. |
| RF-15: Retención de 10 minutos y pago que caduca | La reserva pendiente ya ocupa el rango por la restricción anterior. Una tarea programada (Spring `@Scheduled`, cada minuto) pasa a `CANCELADO` los pagos cuyo `caduca_en` ha pasado y a `CANCELADA` sus reservas; además, al crear una reserva se liberan antes las caducadas del mismo espacio. |
| RF-16: Precio por tipo y temporada | `TARIFA` tiene una fila por tipo de habitación (o sala) y temporada; restricciones `UNIQUE` evitan duplicados y un `CHECK` exige tipo o sala, nunca ambos. Los periodos de temporada llevan `EXCLUDE` para no solaparse. |
| RF-26: Origen y cambios de la reserva | `origen`, `creada_por` y `creada_en` al crearla; `modificada_en` en cada cambio y `cancelada_en` al cancelarla. |
| RF-01: Sin reservas en espacios bloqueados | Se comprueba `BLOQUEO` activo al reservar, en la misma transacción. Los bloqueos entre sí también llevan `EXCLUDE`. |
| «No se bloquea con reservas activas» | Al crear un bloqueo, el servicio busca reservas `PENDIENTE_PAGO` o `CONFIRMADA` en ese periodo y lo rechaza. |
| RF-03: Reservar solo con sesión | El endpoint de crear reserva exige usuario autenticado. |
| RF-40: Avanzar solo con la cuenta activada | En Angular no se pasa de «Identificarse» sin cuenta `ACTIVO`; además, en las reservas web el mismo endpoint lo vuelve a exigir. |
| RF-41: Servicios de cada sala | Al reservar una sala, el servicio comprueba que los suplementos elegidos están en `SALA_SUPLEMENTO`. |
| RNF-01: Cifrado | `password_hash` (hash con sal, p. ej. BCrypt de Spring Security) y tokens guardados como hash. |
| Cancelar libera el espacio | Al pasar a `CANCELADA`, la reserva sale de la restricción y el rango queda libre. |

---

## 3. Diagramas de estados

### Reserva

![Diagrama de estados de la reserva](diagramas/Diagrama-estados-reserva.png)

<details>
<summary>Código Mermaid</summary>

```text
stateDiagram-v2
    [*] --> PENDIENTE_PAGO : reserva web con tarjeta (espacio retenido 10 min)
    [*] --> CONFIRMADA : pago en el hotel o reserva de recepción
    PENDIENTE_PAGO --> CONFIRMADA : pago correcto
    PENDIENTE_PAGO --> PENDIENTE_PAGO : pago rechazado, reintento dentro de los 10 min
    PENDIENTE_PAGO --> CANCELADA : el pago se cancela o caduca a los 10 min (se libera el espacio)
    CONFIRMADA --> CONFIRMADA : modificar fechas (cliente hasta 48 h antes, recepción siempre)
    CONFIRMADA --> CANCELADA : cancelar (cliente hasta 48 h antes, recepción siempre)
    CANCELADA --> [*]
    CONFIRMADA --> [*] : fecha de salida pasada
```

</details>

### Pago

![Diagrama de estados del pago](diagramas/Diagrama-estados-pago.png)

> Revisión del profesor: el pago se cancela si no se completa en el tiempo establecido (10 minutos, `caduca_en`).

<details>
<summary>Código Mermaid</summary>

```text
stateDiagram-v2
    [*] --> PENDIENTE : se crea (con tarjeta, caduca a los 10 min)
    PENDIENTE --> PAGADO : TPVV correcto o cobro en el hotel
    PENDIENTE --> RECHAZADO : TPVV rechaza
    RECHAZADO --> PENDIENTE : reintentar (antes de que caduque)
    PENDIENTE --> CANCELADO : el cliente cancela o caduca el plazo
    RECHAZADO --> CANCELADO : caduca el plazo sin reintentar
    PAGADO --> REEMBOLSADO : cancelación con devolución
    PAGADO --> [*]
    CANCELADO --> [*] : la reserva pasa a CANCELADA
    REEMBOLSADO --> [*]
```

</details>

---

## 4. Diagramas de secuencia

### 4.1 Reserva web con pago por tarjeta (CU-05)

> El TPVV integrado (PLP, #63) no tiene página de pago ni avisa del resultado. En vez de la redirección que muestra la imagen, Angular pide a la API que cobre (`POST /reservas/{localizador}/pago`) con una tarjeta de prueba y el TPVV responde al momento. El código de abajo ya lo recoge; la imagen está pendiente de actualizar.

![Diagrama de secuencia de la reserva web](diagramas/Diagrama-secuencia-reserva-web-pago.png)

<details>
<summary>Código Mermaid</summary>

```text
sequenceDiagram
    actor C as Cliente
    participant A as Angular
    participant S as API Spring Boot
    participant DB as PostgreSQL
    participant T as TPVV (banco)
    participant M as Correo

    C->>A: Elige habitación, régimen y «Confirmar y pagar»
    A->>S: POST /reservas (requiere sesión)
    S->>DB: Libera retenciones caducadas · revalida disponibilidad (sin bloqueo ni solape)
    alt Ya no está disponible
        S-->>A: 409 «Esta habitación ya no está disponible»
        A-->>C: Vuelve a resultados
    else Disponible
        S->>DB: Asigna habitación · precio según tipo y temporada · reserva PENDIENTE_PAGO (retenida 10 min) + pago PENDIENTE (caduca en 10 min)
        S-->>A: Reserva retenida y hora límite para pagar
        C->>A: Elige una tarjeta de prueba
        A->>S: POST /reservas/{localizador}/pago
        S->>DB: Guarda la factura del intento
        S->>T: POST /pay (importe y factura, sin datos de tarjeta)
        alt Pago correcto
            T-->>S: Pago aprobado
            S->>DB: Pago PAGADO · reserva CONFIRMADA
            S->>M: Correo de confirmación
            S-->>A: Reserva confirmada (localizador, habitación)
            A-->>C: Pantalla «Reserva confirmada»
        else Pago rechazado o cancelado
            T-->>S: Pago rechazado (422)
            S->>DB: Pago RECHAZADO (la reserva sigue retenida)
            S-->>A: Pago fallido
            A-->>C: «No se ha realizado ningún cargo» · Reintentar
            opt El cliente abandona o pasan 10 minutos sin pagar
                Note over S,DB: Tarea programada (cada minuto)
                S->>DB: Pago CANCELADO · reserva CANCELADA · espacio liberado
            end
        end
    end
```

</details>

### 4.2 Reserva en recepción con cliente nuevo (CU-06, CU-07, CU-08)

![Diagrama de secuencia de la reserva en recepción](diagramas/Diagrama-secuencia-reserva-recepcion.png)

<details>
<summary>Código Mermaid</summary>

```text
sequenceDiagram
    actor R as Recepcionista
    participant A as Angular
    participant S as API Spring Boot
    participant DB as PostgreSQL
    participant M as Correo
    actor C as Cliente

    R->>A: Espacio y fechas
    A->>S: Buscar disponibilidad
    S-->>A: Tipos disponibles (sin bloqueados, ocupados ni retenidos)
    R->>A: Busca al cliente por correo o teléfono
    A->>S: GET /clientes?q=...
    alt El cliente ya tiene cuenta
        S-->>A: Cliente encontrado (se reutiliza, no se envía correo de alta)
    else No existe
        R->>A: Rellena los datos mínimos del cliente
        A->>S: POST /clientes
        S->>DB: Usuario CLIENTE en PENDIENTE_ACTIVACION + token de activación
        S->>M: Enlace de activación (nunca la contraseña)
        M-->>C: Correo con enlace para elegir contraseña
    end
    R->>A: Confirma reserva
    A->>S: POST /reservas (origen RECEPCION)
    S->>DB: Revalida disponibilidad · crea reserva CONFIRMADA + pago
    S->>M: Correo de confirmación al cliente
    S-->>A: Localizador y habitación asignada
    A-->>R: Muestra localizador y habitación para dárselos al cliente
```

</details>

---

## 5. Arquitectura

![Diagrama de arquitectura](diagramas/Arquitectura.png)

> El «TPVV del banco» del diagrama es el que ofrece otro grupo de la asignatura.

<details>
<summary>Código Mermaid</summary>

```text
flowchart LR
    subgraph Cliente["Navegador"]
        NG["Angular\n(web escaparate, área cliente,\npaneles de recepción y webmaster)"]
    end
    subgraph Servidor["Backend Java · Spring Boot"]
        direction TB
        CTL["Controladores REST"]
        SEC["Autenticación y roles\n(CLIENTE · RECEPCION · WEBMASTER)"]
        SRV["Servicios:\nDisponibilidad · Reservas · Bloqueos\nTarifas · Informes · Correo"]
        JOB["Tarea programada (cada minuto):\ncancelar pagos caducados\ny liberar sus reservas"]
        REP["Repositorios (JPA)"]
        CTL --> SEC --> SRV --> REP
        JOB --> REP
    end
    DB[("PostgreSQL")]
    SMTP["Servidor de correo\n(activación y confirmaciones)"]
    TPVV["TPVV del banco\n(pago con tarjeta)"]

    NG -- "HTTPS · JSON" --> CTL
    REP --> DB
    SRV --> SMTP
    SRV <--> TPVV
```

</details>

---

## 6. Decisiones tomadas

**Decididas por el equipo y acordadas con el profesor**
- Una reserva = un solo espacio, sin carrito (RF-14). Se comentó con el profesor y se queda así.
- Contraseña: enlace de un solo uso, nunca por correo (RF-06). Se comentó con el profesor y se queda así.
- Registro durante una reserva: no se pasa de «Identificarse» hasta activar la cuenta; el sistema lo detecta, activa «Continuar con mi reserva» e inicia la sesión automáticamente (RF-39, RF-40, RF-42).
- Retención de 10 minutos durante el pago, con liberación si se cancela, se rechaza sin reintento o caduca (RF-15).
- Tarifa por tipo de habitación (o sala) y temporada, con la temporada relacionada con la tarifa (revisión del profesor). Las fechas de cada temporada van en sus periodos.
- El pago con tarjeta se cancela si no se completa en 10 minutos, y la reserva con él (revisión del profesor).
- Sin tabla de historial de reservas: bastan las dos relaciones de la reserva con el usuario (cliente y quien la creó); además se guarda cuándo se modificó por última vez (revisión del profesor).
- Cada noche se cobra con la tarifa de su temporada (RF-16).
- Sala por día completo: 8 × tarifa por hora (RF-17).
- Instalaciones del escaparate en una tabla; textos fijos y contacto en el frontend. Mensajes de contacto en `MENSAJE_CONTACTO`.
- Mockup 5: ya incluye la pantalla «Instalaciones» (mantenimiento de las zonas del escaparate), que corresponde a la tabla `INSTALACION` y sus fotos.