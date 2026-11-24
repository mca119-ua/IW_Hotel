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
- F-W1. Mantener (alta, baja, modificación, consulta) todas las entidades: habitaciones, salas, tarifas, usuarios y reservas.
- F-W2. Acceder a informes de reservas.
- F-W3. Acceder a informes de ocupación de habitaciones.
- F-W4. Acceder a otros informes con datos agregados (p. ej. ingresos por mes, ocupación por planta).
- F-W5. Hereda las funcionalidades de Recepción y de Cliente.

### Recepción
- F-R1. Añadir reservas atendidas por teléfono o en mostrador.
- F-R2. Solicitar los datos del cliente en el momento de la reserva.
- F-R3. Crear una cuenta nueva de cliente.
- F-R4. Enviar al cliente un correo con la contraseña y los datos de acceso.
- F-R5. Bloquear habitaciones/salas para que no sean reservables.
- F-R6. Desbloquear habitaciones/salas.

### Cliente / Visitante
- F-C1. Ver la web escaparate (instalaciones, fotos del hotel y habitaciones).
- F-C2. Buscar disponibilidad por fechas y características (plazas, vistas, etc.).
- F-C3. Reservar una habitación o sala (requiere sesión iniciada).
- F-C4. Registrarse.

### Transversales (implícitas en el enunciado)
- F-T1. Las salas de conferencias (con aforo y descripción) también son reservables.
- F-T2. Cada habitación y sala tiene su tarifa.
- F-T3. Control de acceso por roles.
- F-T4. Iniciar sesión.

### Opcionales (a decidir con el profesor)
- O-1. Asociar una o varias fotos a cada habitación/sala.
- O-2. Tarifas según temporada (alta, media, baja) y servicios adicionales: régimen (solo alojamiento, desayuno, media pensión, pensión completa) para habitaciones; (solo sala, con cátering, con asistentes) para salas.
- O-3. Perfil cliente: histórico de sus reservas.
- O-4. Interoperación: pagos con TPVV; tienda online; servicios de clínica/gimnasio; habitaciones de otros hoteles en el buscador; ofrecer habitaciones en otros hoteles.

---

## 3. Entidades identificadas
Habitación, Sala, Reserva, Usuario (con rol), Tarifa, Bloqueo.
Si se implementan opcionales: Foto, Temporada, Régimen/Servicio adicional.

---

## 4. Requisitos

### Funcionales
| ID | Requisito |
|---|---|
| RF-01 | El sistema impedirá reservas en habitaciones/salas bloqueadas. |
| RF-02 | El sistema impedirá reservas solapadas sobre un mismo espacio. |
| RF-03 | El sistema impedirá reservar sin estar logueado. |
| RF-04 | El sistema permitirá buscar espacios disponibles filtrando por fechas y características. |
| RF-05 | Al crear una reserva presencial/telefónica, el sistema creará una cuenta de cliente con los datos solicitados. |
| RF-06 | Al crear la cuenta de cliente, el sistema enviará un correo con la contraseña y los datos de acceso. |
| RF-07 | El sistema permitirá a Recepción bloquear y desbloquear habitaciones/salas. |
| RF-08 | El sistema permitirá al Webmaster mantener (CRUD) habitaciones, salas, tarifas, usuarios y reservas. |
| RF-09 | El sistema ofrecerá informes de reservas, de ocupación de habitaciones y otros con datos agregados, solo al Webmaster. |
| RF-10 | El sistema permitirá el registro de nuevos clientes y el inicio de sesión de todos los perfiles. |
| RF-11 | Todo espacio (habitación o sala) tendrá una tarifa asociada. |
| RF-12 | La web escaparate será accesible sin iniciar sesión. |
| RF-13 | Cada perfil privado tiene una página principal tipo dashboard. |

### No funcionales
| ID | Requisito |
|---|---|
| RNF-01 | El sistema mantendrá cifrada la información sensible de los usuarios. |
| RNF-02 | El Webmaster tendrá todos los permisos de Recepción (hacer reservas, bloquear habitaciones/salas, crear cuentas de cliente…) y de Cliente (reservar), más los suyos propios. |
| RNF-03 | Tecnologías: PostgreSQL, Java con Spring Boot y Angular. |
| RNF-04 | Acceso a cada funcionalidad restringido por rol (autenticación y autorización). |
| RNF-05 | La web será usable en móvil y escritorio (diseño adaptable). |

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
| CU-08 | Enviar correo con datos de acceso | (incluido en CU-07) |
| CU-09 | Bloquear habitación/sala | Recepcionista |
| CU-10 | Desbloquear habitación/sala | Recepcionista |
| CU-11 | Mantener entidades | Webmaster |
| CU-12 | Consultar informe de reservas | Webmaster |
| CU-13 | Consultar informe de ocupación | Webmaster |
| CU-14 | Consultar otros informes agregados | Webmaster |

Relaciones: CU-05 incluye CU-03; CU-05 y CU-06 incluyen la comprobación de disponibilidad (RF-01, RF-02); CU-06 incluye CU-07; CU-07 incluye CU-08. El Webmaster hereda de Recepcionista y de Cliente.

### Fichas principales

**CU-05 Reservar habitación/sala**
- Actor: Cliente. Precondición: sesión iniciada (RF-03).
- Flujo principal: 1) el cliente busca disponibilidad (CU-04); 2) selecciona espacio y fechas; 3) el sistema comprueba que no está bloqueado ni solapado; 4) el sistema calcula la tarifa; 5) el cliente confirma; 6) el sistema registra la reserva.
- Alternativos: 1a) sin sesión → redirige a CU-03/CU-02. 3a) espacio no disponible → se informa y se vuelve a la búsqueda.
- Postcondición: reserva creada; el espacio queda ocupado en esas fechas.

**CU-06 Registrar reserva presencial/telefónica**
- Actor: Recepcionista. Precondición: sesión iniciada con rol Recepción.
- Flujo principal: 1) selecciona espacio y fechas; 2) el sistema comprueba disponibilidad; 3) introduce los datos del cliente; 4) el sistema crea la cuenta (CU-07) y envía el correo (CU-08); 5) se registra la reserva.
- Alternativos: 2a) no disponible → se informa. 3a) el cliente ya existe → se reutiliza su cuenta (**a confirmar**).
- Postcondición: reserva y cuenta de cliente creadas; correo enviado.

**CU-09 Bloquear habitación/sala**
- Actor: Recepcionista. Precondición: sesión con rol Recepción.
- Flujo principal: 1) selecciona espacio; 2) indica fechas y motivo; 3) el sistema registra el bloqueo.
- Alternativo: 3a) existen reservas en ese periodo → el sistema avisa (**a confirmar el comportamiento**).
- Postcondición: el espacio no es reservable en ese periodo (RF-01).

**CU-12 / CU-13 Informes**
- Actor: Webmaster. Flujo: elige informe y rango de fechas; el sistema muestra los datos agregados.

---

## 6. Historias de usuario

### Cliente
| ID | Historia | Criterios de aceptación |
|---|---|---|
| HU-01 | Como visitante, quiero ver la web del hotel con sus instalaciones y fotos para conocer el hotel antes de reservar. | Accesible sin sesión. |
| HU-02 | Como visitante, quiero registrarme para poder reservar. | Se crea la cuenta; contraseña almacenada cifrada. |
| HU-03 | Como cliente, quiero iniciar sesión para acceder a mi cuenta. | Credenciales erróneas → mensaje de error. |
| HU-04 | Como cliente, quiero buscar habitaciones/salas por fechas y características para encontrar la que me conviene. | Solo se muestran espacios disponibles y no bloqueados. |
| HU-05 | Como cliente, quiero reservar una habitación/sala para poder alojarme en el hotel. | Requiere sesión; no permite solapamientos. |

### Recepción
| ID | Historia | Criterios de aceptación |
|---|---|---|
| HU-06 | Como recepcionista, quiero registrar reservas de clientes por teléfono o en mostrador para atenderlos sin que usen la web. | Se piden los datos del cliente; se valida disponibilidad. |
| HU-07 | Como recepcionista, quiero crear una nueva cuenta de cliente para que el cliente pueda hacer reservas. | La cuenta queda activa. |
| HU-08 | Como recepcionista, quiero enviar un correo con sus datos de acceso al cliente para que pueda loguearse. | El correo contiene usuario y contraseña. |
| HU-09 | Como recepcionista, quiero bloquear una habitación/sala para que no pueda reservarse mientras está en reparación. | Un espacio bloqueado no aparece como reservable. |
| HU-10 | Como recepcionista, quiero desbloquear un espacio para que vuelva a poder reservarse. | Vuelve a aparecer en la búsqueda. |

### Webmaster
| ID | Historia | Criterios de aceptación |
|---|---|---|
| HU-11 | Como webmaster, quiero mantener habitaciones, salas, tarifas, usuarios y reservas para mantener actualizado el sistema. | CRUD completo de cada entidad. |
| HU-12 | Como webmaster, quiero acceder a informes de reservas para tener control de las reservas que se hacen. | Filtro por rango de fechas. |
| HU-13 | Como webmaster, quiero acceder a informes de ocupación de habitaciones para saber cuántas habitaciones se ocupan en cierto tiempo. | Filtro por rango de fechas. |
| HU-14 | Como webmaster, quiero acceder a otros informes con datos agregados para analizar la actividad del hotel. | Informes concretos por definir. |
| HU-15 | Como webmaster, quiero disponer de todos los permisos de recepción y cliente para poder cubrir cualquier tarea. | Ver RNF-02. |

---

## 7. Pendiente de preguntar al profesor

**Sobre los opcionales**
- ¿Qué opcionales debe implementar nuestro equipo (fotos, tarifas por temporada y régimen, histórico de reservas, interoperación)?
- Si se elige alguno de interoperación (TPVV, tienda, clínica/gimnasio, otros hoteles): ¿se proporciona una API o servicio con el que integrarse?

**Otras dudas de análisis**
- ¿Las reservas se gestionan por días, por horas o ambas? (Ambas)
- ¿Una reserva puede incluir varias habitaciones/salas? (Sí)
- ¿Se pueden cancelar o modificar reservas, y quién puede hacerlo? (El cliente hasta 48 horas antes por web y en recepción, en cualquier momento)
- ¿Cuántos y qué tipos de informes agregados se esperan? (Ingresos por mes y uso de salas)
- ¿Qué ocurre al bloquear un espacio que ya tiene reservas? (No se puede bloquear si hay reservas activas)
- Si un cliente ya tiene cuenta, ¿Recepción debe reutilizarla en vez de crear otra? (Sí)
- Enviar la contraseña por correo es inseguro. ¿De qué otra manera se podría hacer?
- ¿Se reserva una habitación concreta o un tipo de habitación que luego se asigna en recepción? (Habitación concreta)
- ¿Un cliente puede reservar salas desde la web o solo habitaciones? (Ambas)
- La tarifa, ¿es por habitación, por persona o por noche? (Por habitación y por noche)