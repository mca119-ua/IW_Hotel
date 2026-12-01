# Diagramas — Hotel Imperial (Grupo 4)

Fuentes: [Especificacion.md](Especificacion.md), los mockups 1–5 y las respuestas del profesor.
Los diagramas están hechos en Mermaid y se muestran como imágenes ([diagramas/](diagramas/)). Debajo de cada una está su código, plegado. Las imágenes salen de https://mermaid.live, salvo la del diagrama de datos, que está retocada (ver sección 1). Si se cambia un código, hay que actualizar también su imagen. Los scripts de la BD son las migraciones Flyway [V1__esquema_inicial.sql](../backend/src/main/resources/db/migration/V1__esquema_inicial.sql), [V2__sesiones_y_datos_de_salas.sql](../backend/src/main/resources/db/migration/V2__sesiones_y_datos_de_salas.sql) y [V3__fotos_subidas.sql](../backend/src/main/resources/db/migration/V3__fotos_subidas.sql).

Contenido:
1. Diagrama de datos (entidad-relación)
2. Decisiones del modelo
3. Diagramas de estados (reserva y pago)
4. Diagramas de secuencia (reserva web y reserva en recepción)
5. Arquitectura
6. Decisiones tomadas

---

## 1. Diagrama de datos (entidad-relación)

![Diagrama entidad-relación](diagramas/datos-entidad-relacion.png)

> La imagen es una versión retocada del diagrama: muestra las mismas tablas, campos y relaciones que el código, con otro diseño, una leyenda, algunos comentarios y los valores de los enumerados en un recuadro aparte. No incluye las notas de cada campo (por ejemplo, «10 min, solo PENDIENTE_PAGO»): están en el código y en la [imagen original exportada de mermaid.live](diagramas/datos-entidad-relacion-original.png).

<details>
<summary>Código Mermaid</summary>

```text
erDiagram
    USUARIO ||--o{ RESERVA : "es cliente de"
    USUARIO ||--o{ RESERVA : "crea"
    USUARIO ||--o{ TOKEN_ACCESO : "recibe"
    USUARIO ||--o{ SESION : "abre"
    USUARIO ||--o{ BLOQUEO : "crea"
    USUARIO ||--o{ HISTORIAL_RESERVA : "realiza"

    ESPACIO ||--o| HABITACION : "es una"
    ESPACIO ||--o| SALA : "es una"
    ESPACIO ||--o{ TARIFA : "tiene"
    ESPACIO ||--o{ BLOQUEO : "puede tener"
    ESPACIO ||--o{ RESERVA : "se reserva en"
    ESPACIO |o--o{ FOTO : "tiene"

    INSTALACION |o--o{ FOTO : "tiene"
    FOTO ||--o| FOTO_CONTENIDO : "guarda su imagen en"
    TIPO_HABITACION ||--o{ HABITACION : "clasifica"
    SALA ||--o{ SALA_EQUIPAMIENTO : "dispone de"
    SALA ||--o{ SALA_SUPLEMENTO : "ofrece"
    SUPLEMENTO ||--o{ SALA_SUPLEMENTO : "se ofrece en"

    RESERVA ||--o{ RESERVA_SUPLEMENTO : "incluye"
    SUPLEMENTO ||--o{ RESERVA_SUPLEMENTO : "se aplica en"
    RESERVA ||--o{ PAGO : "tiene"
    RESERVA ||--o{ HISTORIAL_RESERVA : "registra"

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
        enum nivel "BAJA, MEDIA, ALTA"
        date fecha_inicio
        date fecha_fin
    }
    TARIFA {
        bigint id PK
        bigint espacio_id FK
        enum nivel "BAJA, MEDIA, ALTA"
        decimal precio "por noche (habitación) o por hora (sala)"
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
        enum estado "PENDIENTE, PAGADO, RECHAZADO, REEMBOLSADO"
        decimal importe
        string referencia_tpvv
        timestamp fecha
    }
    HISTORIAL_RESERVA {
        bigint id PK
        bigint reserva_id FK
        bigint usuario_id FK
        timestamp fecha
        string accion
        string detalle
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

`TEMPORADA` y `MENSAJE_CONTACTO` no tienen línea porque no son claves ajenas: la temporada se aplica comparando la fecha de cada noche con `TEMPORADA` y tomando el `nivel` para elegir la `TARIFA`; el mensaje de contacto es independiente. Una `FOTO` pertenece a un espacio o a una instalación, nunca a las dos.

---

## 2. Decisiones del modelo

| Decisión | Motivo |
|---|---|
| **Una reserva = un único espacio** (sin tabla de líneas) | Decisión del equipo, igual que el mockup 1 («no hay carrito»). `RESERVA` guarda directamente el espacio, las fechas y el precio. |
| **`ESPACIO` como supertipo de `HABITACION` y `SALA`** (clave compartida) | Habitaciones y salas son «todas reservables» y tienen tarifa, fotos y bloqueos. `TARIFA`, `BLOQUEO` y `RESERVA` apuntan a una sola tabla. |
| **Una sola tabla `USUARIO` con `rol`** | Los tres perfiles comparten login. El webmaster tiene los permisos de recepción y cliente (RNF-02), que se resuelven por rol. |
| **`TOKEN_ACCESO`: enlace en lugar de contraseña** | La cuenta nueva queda en `PENDIENTE_ACTIVACION` y el cliente elige su contraseña desde un enlace de un solo uso que caduca (15 min en el mockup de recuperación). No se envía ninguna contraseña (RNF-01). |
| **Cuenta activada para pasar de «Identificarse»** | Al registrarse durante una reserva se inicia sesión con la cuenta aún en `PENDIENTE_ACTIVACION`. Angular consulta cada pocos segundos el estado de la cuenta y, cuando pasa a `ACTIVO` (correo confirmado y contraseña elegida), activa «Continuar con mi reserva». Funciona aunque el enlace se abra en otro dispositivo (RF-39, RF-40, RF-42). |
| **`SESION` como tabla** | El cliente ve sus sesiones abiertas y puede cerrar una o todas (RF-31); «recordarme» alarga la caducidad (RNF-06). Se guarda solo el hash. |
| **Equipamiento y servicios por sala** | `SALA_EQUIPAMIENTO` permite filtrar las salas (RF-04) y `SALA_SUPLEMENTO` indica qué servicios ofrece cada una (RF-41). |
| **`inicio` / `fin` como fecha-hora** | Habitaciones por noches (entrada 15:00, salida 12:00) y salas por horas o por día. Un mismo rango sirve para todo y para detectar solapes. |
| **Habitación concreta en la reserva** | El cliente elige tipo, pero la habitación se asigna automáticamente al reservar y se muestra (214, planta 2). |
| **Retención de 10 minutos en `PENDIENTE_PAGO`** | Una reserva pendiente de pago cuenta como ocupada hasta `retenida_hasta`, así nadie más puede reservar ese espacio. Si el pago se cancela o caduca, pasa a `CANCELADA` y el espacio queda libre. |
| **Precios congelados** (`precio_espacio`, `precio_unitario`) | Cambiar una tarifa no altera las reservas ya hechas (aviso del mockup 5). |
| **`TARIFA` por espacio y nivel de temporada** | Cada habitación/sala tiene su tarifa (enunciado), por noche o por hora. La matriz «tipo × temporada» de la pantalla es solo una ayuda para rellenar estas filas. |
| **Precio de cada noche según su temporada** | En una estancia que cruza temporadas se suma cada noche a la tarifa de su fecha (RF-16). Se guarda solo el total congelado. |
| **Sala por día completo = 8 × tarifa/hora** | Decisión del equipo (RF-17). Se calcula, no se guarda en ninguna columna. |
| **`SUPLEMENTO` único para régimen y servicios de sala** | Solo alojamiento / desayuno / media pensión / pensión completa (por noche) y solo sala / cátering (por persona) / asistentes (por hora) son el mismo concepto con ámbito distinto. |
| **`PAGO` separado de `RESERVA`** | Hay reintentos y pagos rechazados, y dos métodos: tarjeta mediante TPVV o pago en el hotel. |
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
| RF-15: Retención de 10 minutos | La reserva pendiente ya ocupa el rango por la restricción anterior. Una tarea programada (Spring `@Scheduled`, cada minuto) pasa a `CANCELADA` las retenciones caducadas; además, al crear una reserva se liberan antes las caducadas del mismo espacio. |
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

![Diagrama de estados de la reserva](diagramas/estados-reserva.png)

<details>
<summary>Código Mermaid</summary>

```text
stateDiagram-v2
    [*] --> PENDIENTE_PAGO : reserva web con tarjeta (espacio retenido 10 min)
    [*] --> CONFIRMADA : pago en el hotel o reserva de recepción
    PENDIENTE_PAGO --> CONFIRMADA : pago correcto
    PENDIENTE_PAGO --> PENDIENTE_PAGO : pago rechazado, reintento dentro de los 10 min
    PENDIENTE_PAGO --> CANCELADA : pago cancelado, rechazado sin reintento o 10 min agotados (se libera el espacio)
    CONFIRMADA --> CONFIRMADA : modificar fechas (cliente hasta 48 h antes, recepción siempre)
    CONFIRMADA --> CANCELADA : cancelar (cliente hasta 48 h antes, recepción siempre)
    CANCELADA --> [*]
    CONFIRMADA --> [*] : fecha de salida pasada
```

</details>

### Pago

![Diagrama de estados del pago](diagramas/estados-pago.png)

<details>
<summary>Código Mermaid</summary>

```text
stateDiagram-v2
    [*] --> PENDIENTE
    PENDIENTE --> PAGADO : TPVV correcto o cobro en el hotel
    PENDIENTE --> RECHAZADO : TPVV rechaza
    RECHAZADO --> PENDIENTE : reintentar (mientras dure la retención)
    PAGADO --> REEMBOLSADO : cancelación con devolución
    PAGADO --> [*]
    REEMBOLSADO --> [*]
```

</details>

---

## 4. Diagramas de secuencia

### 4.1 Reserva web con pago por tarjeta (CU-05)

![Diagrama de secuencia de la reserva web](diagramas/secuencia-reserva-web.png)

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
        S->>DB: Asigna habitación · crea reserva PENDIENTE_PAGO (retenida 10 min) + pago PENDIENTE
        S-->>A: Datos para redirigir a la pasarela
        A->>T: Redirección (la tarjeta se escribe solo en el banco)
        alt Pago correcto
            T-->>S: Notificación de pago OK
            S->>DB: Pago PAGADO · reserva CONFIRMADA
            S->>M: Correo de confirmación
            S-->>A: Reserva confirmada (localizador, habitación)
            A-->>C: Pantalla «Reserva confirmada»
        else Pago rechazado o cancelado
            T-->>S: Notificación de pago KO
            S->>DB: Pago RECHAZADO (la reserva sigue retenida)
            S-->>A: Pago fallido
            A-->>C: «No se ha realizado ningún cargo» · Reintentar / Pagar en el hotel
            opt El cliente abandona o pasan 10 minutos
                S->>DB: Reserva CANCELADA · espacio liberado
            end
        end
    end
```

</details>

### 4.2 Reserva en recepción con cliente nuevo (CU-06, CU-07, CU-08)

![Diagrama de secuencia de la reserva en recepción](diagramas/secuencia-reserva-recepcion.png)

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

![Diagrama de arquitectura](diagramas/arquitectura.png)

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
        JOB["Tarea programada:\nliberar retenciones caducadas"]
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
    NG -. "redirección de pago" .-> TPVV
```

</details>

---

## 6. Decisiones tomadas

**Decididas por el equipo y acordadas con el profesor**
- Una reserva = un solo espacio, sin carrito (RF-14). Se comentó con el profesor y se queda así.
- Contraseña: enlace de un solo uso, nunca por correo (RF-06). Se comentó con el profesor y se queda así.
- Registro durante una reserva: sesión automática, pero no se pasa de «Identificarse» hasta activar la cuenta; el sistema lo detecta y activa «Continuar con mi reserva» (RF-39, RF-40, RF-42).
- Retención de 10 minutos durante el pago, con liberación si se cancela, se rechaza sin reintento o caduca (RF-15).
- Tarifa por habitación y nivel de temporada; la matriz por tipo es solo una ayuda en pantalla.
- Cada noche se cobra con la tarifa de su temporada (RF-16).
- Sala por día completo: 8 × tarifa por hora (RF-17).
- Instalaciones del escaparate en una tabla; textos fijos y contacto en el frontend. Mensajes de contacto en `MENSAJE_CONTACTO`.
- Mockup 5: ya incluye la pantalla «Instalaciones» (mantenimiento de las zonas del escaparate), que corresponde a la tabla `INSTALACION` y sus fotos.