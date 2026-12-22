# Fase de análisis — Sitio web del hotel

**Tecnologías acordadas con el profesor:** PostgreSQL (BBDD), Java + Spring Boot (backend), Angular (frontend).

---

## 1. Actores

| Actor | Descripción |
|---|---|
| Visitante | Usuario no autenticado. Ve la web escaparate. |
| Cliente | Usuario registrado. Busca y reserva. |
| Recepcionista | Personal de recepción. Gestiona reservas presenciales/telefónicas y bloqueos. |
| Webmaster | Administrador. Tiene todos los permisos (RNF-02). |

---

## 2. Funcionalidades

### Webmaster
- F-W1. Mantener (alta, baja, modificación, consulta) todas las entidades: habitaciones, salas, tarifas, temporadas, suplementos, instalaciones del escaparate, usuarios y reservas.
- F-W2. Acceder a informes de reservas.
- F-W3. Acceder a informes de ocupación de habitaciones.
- F-W4. Acceder a otros informes con datos agregados (ingresos por mes y uso de salas).
- F-W5. Hereda las funcionalidades de Recepción y de Cliente.
- F-W6. Exportar los informes.

### Recepción
- F-R1. Añadir reservas atendidas por teléfono o en mostrador.
- F-R2. Solicitar los datos del cliente en el momento de la reserva.
- F-R3. Crear una cuenta nueva de cliente.
- F-R4. Enviar al cliente un correo con un enlace de activación, desde el que elige su contraseña. Nunca se envía la contraseña por correo.
- F-R5. Bloquear habitaciones/salas para que no sean reservables.
- F-R6. Desbloquear habitaciones/salas.
- F-R7. Consultar el panel del día: llegadas, salidas, ocupación y espacios bloqueados.
- F-R8. Buscar y consultar cualquier reserva, con su cliente, quién la creó y cuándo se creó, modificó o canceló, y modificarla o cancelarla.
- F-R9. Consultar los clientes alojados y el directorio de clientes, y registrar los cobros en el hotel.

### Cliente / Visitante
- F-C1. Ver la web escaparate (instalaciones, fotos del hotel y habitaciones).
- F-C2. Buscar disponibilidad por fechas y características (plazas, vistas, etc.).
- F-C3. Reservar una habitación o sala (requiere sesión iniciada).
- F-C4. Registrarse.
- F-C5. Modificar o cancelar sus reservas.
- F-C6. Consultar sus reservas y descargar el justificante (O-3).
- F-C7. Gestionar su perfil: datos personales, contraseña, sesiones abiertas y comunicaciones.
- F-C8. Descargar sus datos o eliminar su cuenta.
- F-C9. Enviar un mensaje desde la página de contacto.

### Transversales (implícitas en el enunciado)
- F-T1. Las salas de conferencias (con aforo y descripción) también son reservables.
- F-T2. Cada habitación y sala tiene su tarifa.
- F-T3. Control de acceso por roles.
- F-T4. Iniciar sesión.
- F-T5. Recuperar la contraseña.

### Opcionales
- O-1. Asociar una o varias fotos a cada habitación/sala.
- O-2. Tarifas según temporada (alta, media, baja) y servicios adicionales: régimen (solo alojamiento, desayuno, media pensión, pensión completa) para habitaciones; (solo sala, con cátering, con asistentes) para salas.
- O-3. Perfil cliente: histórico de sus reservas.
- O-4. Interoperación: pagos con TPVV, integrando el de otro grupo de la asignatura.

Quedan fuera las demás interoperaciones: tienda online, servicios de clínica/gimnasio, habitaciones de otros hoteles en el buscador y ofrecer habitaciones en otros hoteles.

---

## 3. Entidades identificadas
Habitación, Sala, Reserva (siempre sobre un único espacio), Usuario (con rol), Tarifa, Bloqueo, Pago.
De los opcionales: Foto, Temporada (con sus periodos de fechas), Suplemento (régimen o servicio de sala), Instalación.
De las salas: Equipamiento y servicios que ofrece cada una.
Auxiliares: Token de acceso (enlace de activación o recuperación), Sesión, Mensaje de contacto.
El modelo completo está en [Diagramas.md](Diagramas.md).

---

## 4. Requisitos

### Funcionales
| ID&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp; | Requisito |
|---|---|
| RF-01 | El sistema impedirá reservas en habitaciones/salas bloqueadas. |
| RF-02 | El sistema impedirá reservas solapadas sobre un mismo espacio. |
| RF-03 | El sistema impedirá reservar sin estar logueado. |
| RF-04 | El sistema permitirá buscar espacios disponibles filtrando por fechas y características: en habitaciones, plazas, vistas, planta y precio máximo; en salas, aforo y equipamiento. |
| RF-05 | Al crear una reserva presencial/telefónica, el sistema creará una cuenta de cliente con los datos solicitados, salvo que el cliente ya tenga una, en cuyo caso la reutilizará. |
| RF-06 | Al crear la cuenta de cliente, el sistema enviará un correo con un enlace de un solo uso y con caducidad, desde el que el cliente elige su contraseña. El sistema nunca envía contraseñas por correo. |
| RF-07 | El sistema permitirá a Recepción bloquear y desbloquear habitaciones/salas, indicando fechas y motivo, y registrará quién creó cada bloqueo. |
| RF-08 | El sistema permitirá al Webmaster mantener (CRUD) habitaciones, salas, tarifas, temporadas, suplementos, instalaciones del escaparate, usuarios y reservas. |
| RF-09 | El sistema ofrecerá informes de reservas, de ocupación de habitaciones y otros con datos agregados, solo al Webmaster. |
| RF-10 | El sistema permitirá el registro de nuevos clientes y el inicio de sesión de todos los perfiles. |
| RF-11 | Todo espacio tendrá tarifa: cada tipo de habitación y cada sala tienen un precio por temporada, y una habitación se cobra al precio de su tipo. |
| RF-12 | La web escaparate será accesible sin iniciar sesión. |
| RF-13 | Cada perfil privado tiene una página principal tipo dashboard: el cliente ve su próxima estancia y un resumen de sus reservas; recepción, las llegadas, salidas, ocupación y bloqueos del día; el webmaster, los ingresos, la ocupación, las reservas y el uso de salas del mes. |
| RF-14 | Una reserva se hace sobre un único espacio (habitación o sala) entre dos fechas u horas. No hay carrito ni varias habitaciones por reserva. |
| RF-15 | Al pasar al pago con tarjeta, el espacio queda retenido 10 minutos y no está disponible para otros clientes. Si el pago no se completa en ese tiempo, el sistema cancela el pago y la reserva y libera el espacio. |
| RF-16 | El precio depende del tipo de habitación (o de la sala) y de la temporada: cada noche (o cada hora) se cobra a la tarifa de la temporada a la que pertenece esa fecha; una estancia que cruza temporadas suma cada noche a su tarifa. |
| RF-17 | Una sala reservada por día completo cuesta 8 veces su tarifa por hora. |
| RF-18 | La web escaparate mostrará el catálogo de habitaciones y salas (fotos, características, tarifas y precio estimado), las instalaciones y la página de contacto con los datos del hotel, un mapa y cómo llegar. |
| RF-19 | El sistema no admitirá fechas pasadas ni una salida anterior a la entrada. |
| RF-20 | El sistema impedirá reservar una sala para más asistentes que su aforo. |
| RF-21 | El registro pedirá nombre, apellidos, fecha de nacimiento, nacionalidad, correo, teléfono, país de residencia, código postal y ciudad. En las altas de recepción bastan los datos imprescindibles para la reserva. |
| RF-22 | Antes de confirmar una reserva, el sistema mostrará el desglose del precio (espacio y suplementos, IVA incluido) y la fecha y hora límite de cancelación. |
| RF-23 | La reserva se podrá pagar con tarjeta mediante TPVV o en el hotel. La web del hotel no pedirá ni guardará datos de tarjeta. |
| RF-24 | Cada reserva tendrá un localizador único. Al crearla, el sistema enviará al cliente un correo de confirmación (en recepción se puede desmarcar el envío). |
| RF-25 | Al cancelar una reserva pagada, el importe se devolverá por el mismo método de pago. El sistema avisará al cliente por correo de la cancelación. |
| RF-26 | El sistema guardará el origen de cada reserva (web o recepción), quién la creó y cuándo, y cuándo se modificó o canceló por última vez. |
| RF-27 | Cambiar una tarifa no alterará el precio de las reservas ya hechas. |
| RF-28 | Una habitación o un usuario con reservas no se podrá eliminar desde el mantenimiento: se desactivará. Un espacio desactivado no aparece en la web y un usuario desactivado no puede iniciar sesión. |
| RF-29 | Cada instalación del escaparate tendrá nombre, descripción, horario, destinatarios (cualquiera o solo clientes alojados), fotos y orden, y se podrá ocultar sin borrarla. |
| RF-30 | El formulario de contacto pedirá nombre, correo y mensaje, guardará el mensaje y confirmará el envío. |
| RF-31 | El cliente podrá consultar y editar sus datos personales, cambiar la contraseña mediante un enlace enviado a su correo y cerrar una o todas sus sesiones abiertas. |
| RF-32 | El cliente podrá activar o desactivar en cualquier momento el envío de ofertas y novedades, desactivado por defecto. |
| RF-33 | El cliente podrá descargar sus datos personales y sus reservas. |
| RF-34 | El cliente podrá eliminar su cuenta si no tiene reservas futuras. Se borrarán sus datos personales y las reservas pasadas se conservarán sin nombre. |
| RF-35 | El cliente podrá buscar sus reservas por localizador, descargar el justificante y añadir la estancia a su calendario. |
| RF-36 | Recepción podrá buscar reservas por localizador, cliente o teléfono y filtrarlas por estado, fecha de entrada y tipo. |
| RF-37 | Recepción podrá consultar los clientes alojados (reserva no cancelada en curso hoy) y el directorio de clientes, ver los pagos pendientes y registrar el cobro en el hotel. |
| RF-38 | Los informes se podrán filtrar por rango de fechas y exportar en CSV o PDF, y no mostrarán datos personales. En el de ocupación, las habitaciones bloqueadas se descuentan del total. |
| RF-39 | Al registrarse durante una reserva, el sistema iniciará la sesión del cliente automáticamente y conservará lo que había elegido. |
| RF-40 | En la web, el cliente no podrá pasar del paso «Identificarse», ni por tanto confirmar o pagar (tampoco con pago en el hotel), hasta que su cuenta esté activada: correo confirmado y contraseña elegida desde el enlace (CU-17). |
| RF-41 | El Webmaster indicará qué servicios adicionales ofrece cada sala, y al reservarla solo se podrán elegir esos. |
| RF-42 | En el registro durante una reserva, la casilla de privacidad solo se podrá marcar con todos los datos completos; al marcarla, el sistema creará la cuenta, enviará el correo con el enlace y lo avisará en pantalla. El botón «Continuar con mi reserva» estará desactivado hasta que el sistema detecte que la cuenta se ha activado. Mientras tanto, el cliente podrá corregir el correo o pedir que se le reenvíe. |

### No funcionales
| ID&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp; | Requisito |
|---|---|
| RNF-01 | El sistema mantendrá cifrada la información sensible de los usuarios. |
| RNF-02 | El Webmaster tendrá todos los permisos de Recepción (hacer reservas, bloquear habitaciones/salas, crear cuentas de cliente…) y de Cliente (reservar), más los suyos propios. |
| RNF-03 | Tecnologías: PostgreSQL, Java con Spring Boot y Angular. |
| RNF-04 | Acceso a cada funcionalidad restringido por rol (autenticación y autorización). |
| RNF-05 | La web será usable en móvil y escritorio (diseño adaptable). |
| RNF-06 | La sesión se cerrará por inactividad, con un aviso un minuto antes y sin perder la reserva a medias. El usuario podrá pedir que se le recuerde durante 30 días. |
| RNF-07 | El sistema no revelará qué correos tienen cuenta: el error de acceso será genérico y la recuperación de contraseña responderá igual exista o no la cuenta. |
| RNF-08 | El registro y el formulario de contacto exigirán aceptar la política de privacidad, con la casilla sin marcar de antemano. |
| RNF-09 | Los estados no se distinguirán solo por el color, y los errores se mostrarán explicando cómo corregirlos y sin borrar lo escrito. |

---

## 5. Casos de uso

### Listado
| ID | Caso de uso | Actor |
|---|---|---|
| CU-01 | Ver web escaparate | Visitante, Cliente |
| CU-02 | Registrarse | Visitante |
| CU-03 | Iniciar sesión | Cliente, Recepcionista, Webmaster |
| CU-04 | Buscar disponibilidad | Visitante, Cliente |
| CU-05 | Reservar habitación/sala | Cliente |
| CU-06 | Registrar reserva presencial/telefónica | Recepcionista |
| CU-07 | Crear cuenta de cliente | (incluido en CU-06) |
| CU-08 | Enviar correo con enlace de activación | (incluido en CU-07) |
| CU-09 | Bloquear habitación/sala | Recepcionista |
| CU-10 | Desbloquear habitación/sala | Recepcionista |
| CU-11 | Mantener entidades (habitaciones, salas, tarifas, temporadas, suplementos, instalaciones, usuarios y reservas) | Webmaster |
| CU-12 | Consultar informe de reservas | Webmaster |
| CU-13 | Consultar informe de ocupación | Webmaster |
| CU-14 | Consultar informes de ingresos por mes y uso de salas | Webmaster |
| CU-15 | Modificar o cancelar una reserva | Cliente (hasta 48 h antes), Recepcionista (siempre) |
| CU-16 | Consultar mis reservas (histórico, opcional O-3) | Cliente |
| CU-17 | Activar la cuenta o recuperar la contraseña mediante enlace | Visitante, Cliente pendiente de activación |
| CU-18 | Gestionar mi perfil y seguridad | Cliente |
| CU-19 | Descargar mis datos o eliminar mi cuenta | Cliente |
| CU-20 | Enviar mensaje de contacto | Visitante, Cliente |
| CU-21 | Consultar el panel del día y las reservas | Recepcionista |
| CU-22 | Consultar clientes y registrar cobros | Recepcionista |

Relaciones: CU-05 incluye CU-03; CU-05 y CU-06 incluyen la comprobación de disponibilidad (RF-01, RF-02); CU-06 incluye CU-07; CU-07 incluye CU-08; CU-15 incluye la comprobación de disponibilidad cuando se cambian las fechas. El Webmaster hereda de Recepcionista y de Cliente. El enlace que envía CU-08 es el que se usa en CU-17. El pago (tarjeta mediante TPVV o en el hotel) forma parte del flujo de CU-05.

### Fichas principales

**CU-05 Reservar habitación/sala**
- Actor: Cliente. Precondición para pasar del paso «Identificarse»: sesión iniciada con la cuenta activada (RF-03, RF-40).
- Flujo principal: 1) el cliente busca disponibilidad (CU-04); 2) selecciona fechas y un único espacio (un tipo de habitación, cuyo número concreto se asigna automáticamente al reservar, o una sala); 3) el sistema comprueba que no está bloqueado ni solapado; 4) el sistema calcula la tarifa; 5) el cliente confirma y el sistema vuelve a comprobar la disponibilidad; 6) si paga con tarjeta, el sistema retiene el espacio 10 minutos y lo envía a la pasarela; 7) con el pago correcto, el sistema confirma la reserva (o, si paga en el hotel, la confirma directamente).
- Alternativos: 2a) sin sesión → paso «Identificarse»: inicia sesión (CU-03) o se registra (CU-02). 2b) se registra durante la reserva → con los datos completos y la privacidad aceptada, el sistema crea la cuenta, inicia la sesión, envía el enlace y lo avisa; el cliente elige su contraseña desde el enlace (CU-17), el sistema lo detecta, activa «Continuar con mi reserva» y la reserva sigue en el paso 3 (RF-39, RF-42). Hasta entonces no puede avanzar y el espacio no queda retenido. 3a) espacio no disponible → se informa y se vuelve a la búsqueda. 6a) pago cancelado, rechazado sin reintento o tiempo agotado → se libera el espacio; el cliente puede reintentar mientras dure la retención o pagar en el hotel.
- Postcondición: reserva confirmada; el espacio queda ocupado en esas fechas.

**CU-06 Registrar reserva presencial/telefónica**
- Actor: Recepcionista. Precondición: sesión iniciada con rol Recepción.
- Flujo principal: 1) selecciona espacio y fechas; 2) el sistema comprueba disponibilidad; 3) introduce los datos del cliente; 4) el sistema crea la cuenta (CU-07) y envía el correo con el enlace de activación (CU-08); 5) se registra la reserva.
- Alternativos: 2a) no disponible → se informa. 3a) el cliente ya existe (se busca por correo o teléfono) → se reutiliza su cuenta y no se envía correo de alta.
- Postcondición: reserva y cuenta de cliente creadas; enlace de activación enviado.

**CU-09 Bloquear habitación/sala**
- Actor: Recepcionista. Precondición: sesión con rol Recepción.
- Flujo principal: 1) selecciona espacio; 2) indica fechas y motivo; 3) el sistema registra el bloqueo.
- Alternativo: 3a) existen reservas activas en ese periodo → el sistema no permite el bloqueo y lista las reservas afectadas.
- Postcondición: el espacio no es reservable en ese periodo (RF-01).

**CU-15 Modificar o cancelar una reserva**
- Actores: Cliente (web) y Recepcionista. Precondición: sesión iniciada y reserva confirmada.
- Flujo principal: 1) se elige la reserva; 2) se elige modificar fechas o cancelar; 3) si modifica, el sistema comprueba disponibilidad y muestra la diferencia de precio; 4) se confirma (al cancelar, el cliente puede indicar un motivo); 5) el sistema actualiza o cancela la reserva, libera el espacio si se cancela y envía un correo.
- Alternativos: 1a) el cliente, con menos de 48 h para la entrada, no puede cancelar ni modificar por la web: se le indica que llame a recepción. 3a) las nuevas fechas no están libres → se informa sin perder lo escrito.
- Postcondición: la reserva queda modificada o `CANCELADA` y el espacio queda libre en las fechas liberadas; si estaba pagada y se cancela, se devuelve el importe; si cambian las fechas, se devuelve lo cobrado de más o queda pendiente solo la diferencia (RF-25). Recepción no tiene límite de tiempo.

**CU-17 Activar la cuenta o recuperar la contraseña**
- Actor: Visitante o cliente pendiente de activación (cuenta nueva o contraseña olvidada).
- Flujo principal: 1) recibe un correo con un enlace de un solo uso (de alta, tras registrarse o en CU-08, o de recuperación); 2) abre el enlace; 3) elige su contraseña; 4) el sistema la guarda cifrada, da por confirmado el correo y activa la cuenta; si es una recuperación o un cambio de contraseña, cierra las demás sesiones.
- Alternativos: 2a) enlace caducado (el de alta caduca a las 24 horas y el de recuperación, a los 15 minutos) o ya usado → se ofrece pedir otro.
- Postcondición: la cuenta queda `ACTIVO` con contraseña propia. El sistema nunca envía contraseñas por correo.

**CU-19 Descargar mis datos o eliminar mi cuenta**
- Actor: Cliente. Precondición: sesión iniciada.
- Flujo principal: 1) entra en su perfil; 2) elige descargar sus datos o eliminar la cuenta; 3) si elimina, el sistema explica qué se borra y pide confirmación; 4) el sistema genera la descarga o borra los datos personales (RF-33, RF-34).
- Alternativo: 3a) tiene reservas futuras → no puede eliminar la cuenta hasta que estén canceladas o terminadas.
- Postcondición: el cliente tiene sus datos, o la cuenta queda eliminada y las reservas pasadas se conservan sin nombre.

**CU-12 / CU-13 / CU-14 Informes**
- Actor: Webmaster. Flujo: elige informe y rango de fechas; el sistema muestra los datos agregados; opcionalmente los exporta (RF-38).

---

## 6. Historias de usuario

### Cliente
| ID&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp; | Historia | Criterios de aceptación |
|---|---|---|
| HU-01 | Como visitante, quiero ver la web del hotel con sus instalaciones y fotos para conocer el hotel antes de reservar. | Accesible sin sesión. |
| HU-02 | Como visitante, quiero registrarme para poder reservar. | Se crea la cuenta; la contraseña se elige desde un enlace enviado por correo y se almacena cifrada. Si se registra durante una reserva, la sesión se inicia sola, no se pierde lo elegido y «Continuar con mi reserva» se activa cuando la cuenta queda activada. |
| HU-03 | Como cliente, quiero iniciar sesión para acceder a mi cuenta. | Credenciales erróneas → mensaje de error. |
| HU-04 | Como cliente, quiero buscar habitaciones/salas por fechas y características para encontrar la que me conviene. | Solo se muestran espacios disponibles, no bloqueados y no retenidos por otro cliente. |
| HU-05 | Como cliente, quiero reservar una habitación o sala para poder alojarme en el hotel. | Requiere sesión con la cuenta activada para pasar de «Identificarse»; una reserva es un único espacio; no permite solapamientos; el espacio se retiene 10 minutos durante el pago. |
| HU-16 | Como cliente, quiero modificar o cancelar mi reserva para adaptarla a un cambio de planes. | Solo hasta 48 h antes de la entrada; después, indica que debe llamar a recepción. |
| HU-17 | Como cliente, quiero ver mis reservas para consultar mis estancias pasadas y futuras (opcional O-3). | Reservas separadas por estado, con localizador y habitación; búsqueda por localizador y descarga del justificante. |
| HU-18 | Como cliente nuevo o con contraseña olvidada, quiero elegir mi contraseña desde un enlace de un solo uso para acceder a mi cuenta. | El enlace caduca y solo vale una vez; nunca se envía una contraseña. |
| HU-20 | Como cliente, quiero gestionar mi perfil y mis sesiones para mantener mis datos al día y mi cuenta segura. | Edita sus datos; cambia la contraseña por enlace; cierra una o todas las sesiones; activa o desactiva las ofertas. |
| HU-21 | Como cliente, quiero descargar mis datos o eliminar mi cuenta para ejercer mis derechos sobre ellos. | La eliminación pide confirmación y no se permite con reservas futuras. |
| HU-22 | Como visitante, quiero enviar un mensaje al hotel para resolver mis dudas. | Pide nombre, correo, mensaje y aceptar la privacidad; confirma el envío. |

### Recepción
| ID&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp; | Historia | Criterios de aceptación |
|---|---|---|
| HU-06 | Como recepcionista, quiero registrar reservas de clientes por teléfono o en mostrador para atenderlos sin que usen la web. | Se piden los datos del cliente; se valida disponibilidad. |
| HU-07 | Como recepcionista, quiero crear una nueva cuenta de cliente para que el cliente pueda hacer reservas. | La cuenta queda pendiente de activación hasta que el cliente elige su contraseña desde el enlace. |
| HU-08 | Como recepcionista, quiero enviar al cliente un correo con un enlace de activación para que pueda elegir su contraseña y loguearse. | El correo contiene un enlace de un solo uso que caduca; nunca contiene la contraseña. |
| HU-09 | Como recepcionista, quiero bloquear una habitación/sala para que no pueda reservarse mientras está en reparación. | Un espacio bloqueado no aparece como reservable. |
| HU-10 | Como recepcionista, quiero desbloquear un espacio para que vuelva a poder reservarse. | Vuelve a aparecer en la búsqueda. |
| HU-19 | Como recepcionista, quiero modificar o cancelar cualquier reserva en cualquier momento para atender cambios de última hora. | Sin límite de 48 h; al cancelar se libera el espacio y se avisa al cliente por correo. |
| HU-23 | Como recepcionista, quiero ver el panel del día y buscar reservas para atender a los clientes con rapidez. | Muestra llegadas, salidas, ocupación y bloqueos; busca por localizador, cliente o teléfono. |
| HU-24 | Como recepcionista, quiero consultar los clientes alojados y sus pagos para cobrar los pendientes antes de la salida. | Muestra habitación, fechas, contacto y estado del pago; permite registrar el cobro. |

### Webmaster
| ID&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp; | Historia | Criterios de aceptación |
|---|---|---|
| HU-11 | Como webmaster, quiero mantener habitaciones, salas, tarifas, temporadas, suplementos, instalaciones del escaparate, usuarios y reservas para mantener actualizado el sistema. | CRUD completo de cada entidad; las habitaciones y usuarios con reservas se desactivan en vez de eliminarse; no se admiten dos habitaciones con el mismo número. |
| HU-12 | Como webmaster, quiero acceder a informes de reservas para tener control de las reservas que se hacen. | Filtro por rango de fechas; totales por día, por canal (web o recepción) y canceladas. |
| HU-13 | Como webmaster, quiero acceder a informes de ocupación de habitaciones para saber cuántas habitaciones se ocupan en cierto tiempo. | Filtro por rango de fechas; ocupación por día, por planta y por tipo, sin contar las bloqueadas. |
| HU-14 | Como webmaster, quiero acceder a otros informes con datos agregados para analizar la actividad del hotel. | Ingresos por mes (comparados con el año anterior) y uso e ingresos de cada sala, con filtro por rango de fechas. |
| HU-15 | Como webmaster, quiero disponer de todos los permisos de recepción y cliente para poder cubrir cualquier tarea. | Ver RNF-02. |
| HU-25 | Como webmaster, quiero exportar los informes para usarlos fuera de la web. | CSV o PDF con el mismo rango de fechas que en pantalla; sin datos personales. |

---

## 7. Dudas resueltas y decisiones

**Aclarado con el profesor**
- Gestión de las reservas: por días y por horas.
- Contenido de una reserva: un solo espacio, sin carrito, como en el mockup 1 (RF-14).
- Cancelación y modificación: el cliente, por la web, hasta 48 horas antes; recepción, en cualquier momento (CU-15).
- Informes agregados: ingresos por mes y uso de salas (CU-14).
- Bloqueo de un espacio: no se puede bloquear si tiene reservas activas en ese periodo (CU-09).
- Cliente que ya tiene cuenta: recepción la reutiliza en vez de crear otra (CU-06).
- Contraseña: nunca se envía por correo; el cliente la elige desde un enlace de un solo uso y con caducidad (RF-06).
- Habitación reservada: es una habitación concreta. El cliente elige el tipo y el número se asigna automáticamente al reservar.
- Reservas desde la web: el cliente puede reservar habitaciones y salas.
- Tarifa de las habitaciones: por noche, según el tipo de habitación y la temporada (revisión del diagrama de datos).
- Pago con tarjeta: se cancela si no se completa en el tiempo establecido (revisión del diagrama de datos).
- Historial de reservas: no hace falta una tabla aparte, porque las relaciones de la reserva con su cliente y con quien la creó ya dan bastante información (revisión del diagrama de datos).

**Opcionales que se implementan**
- Fotos (O-1), tarifas por temporada y servicios adicionales (O-2) e histórico de reservas (O-3).
- Interoperación (O-4): solo el pago con TPVV, integrando el de otro grupo de la asignatura.

**Decisiones del equipo**
- Registro durante una reserva: la sesión se inicia automáticamente, pero no se pasa del paso «Identificarse» hasta confirmar el correo y elegir la contraseña, con lo que la cuenta queda activada. El sistema lo detecta y activa «Continuar con mi reserva» (RF-39, RF-40, RF-42).
- Retención durante el pago: el espacio queda retenido 10 minutos; si el pago se cancela, se rechaza sin reintento o caduca, se libera (RF-15).
- Salas por día completo: 8 veces la tarifa por hora (RF-17).
- Tarifa por tipo de habitación (o sala) y temporada: la matriz «tipo × temporada» del mockup 5. Las fechas de cada temporada se guardan como periodos.
- Estancia que cruza temporadas: cada noche se cobra a la tarifa de su temporada (RF-16).
- Instalaciones del escaparate: se guardan en una tabla que mantiene el webmaster; los textos fijos y los datos de contacto del hotel van en el frontend.