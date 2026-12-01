# Planificación de la implementación — Hotel Imperial (Grupo 4)

Orden propuesto para implementar lo definido en [Especificacion.md](Especificacion.md). Las fechas son las de la planificación de la asignatura.

## Sprint 3 (24 de noviembre): base del proyecto

| Tarea | Estado | Dónde |
|---|---|---|
| Entorno de desarrollo y repositorio (backend, frontend, base de datos, «hola mundo») | Hecho | [README](../README.md), `docker-compose.yml`, página `/estado` |
| Migraciones | Hecho | `backend/src/main/resources/db/migration` |
| Datos de prueba (seeds) | Hecho | `backend/src/main/resources/db/seed` |
| Layout principal (cabecera, navegación, pie, rutas) | Hecho | `frontend/src/app/layout` |
| Planificación | Hecho | este documento |

## Sprint 4 (1 y 8 de diciembre): web pública y seguridad

| Tarea | Casos de uso y requisitos |
|---|---|
| Web pública (maqueta o real): portada, habitaciones, salas, instalaciones y contacto | CU-01, CU-20 · RF-12, RF-18, RF-29, RF-30 |
| Inicio y cierre de sesión | CU-03 · RF-10, RNF-07 |
| Registro y activación de la cuenta mediante enlace | CU-02, CU-17 · RF-06, RF-21, RNF-08 |
| Control de acceso por roles y paso de la web pública a la privada | RF-03, RNF-02, RNF-04 |
| API REST documentada: catálogo, mantenimiento del webmaster, disponibilidad con precio y token JWT ([API.md](API.md)) | CU-04, CU-11 · RF-01, RF-02, RF-04, RF-08, RF-11, RF-16, RF-17, RF-19, RF-20, RF-27 a RF-29, RF-41, RNF-07 |

## Bloques siguientes

Aún sin fecha. El orden sigue las dependencias: cada bloque usa lo construido en los anteriores.

| Orden | Bloque | Casos de uso y requisitos | Necesita |
|---|---|---|---|
| 1 | Disponibilidad y precios: búsqueda y cálculo de tarifas | CU-04 · RF-01, RF-02, RF-04, RF-16, RF-17, RF-19, RF-20 | Web pública |
| 2 | Reserva web con pago en el hotel | CU-05 · RF-14, RF-22, RF-24, RF-39 a RF-42 | Bloque 1 y seguridad |
| 3 | Recepción: panel del día, reservas, clientes y bloqueos | CU-06 a CU-10, CU-21, CU-22 · RF-05, RF-07, RF-13, RF-26, RF-36, RF-37 | Bloque 2 |
| 4 | Área de cliente: mis reservas, modificar o cancelar, perfil y sesiones | CU-15, CU-16, CU-18, CU-19 · RF-25, RF-31 a RF-35, RNF-06 | Bloque 2 |
| 5 | Webmaster: mantenimiento de entidades | CU-11 · RF-08, RF-11, RF-27, RF-28 | Seguridad |
| 6 | Webmaster: informes y exportación | CU-12 a CU-14 · RF-09, RF-38 | Bloque 3 |
| 7 | Pago con el TPVV de otro grupo | CU-05 · RF-15, RF-23 | Bloque 2 y acuerdo con el otro grupo |

El pago con TPVV (opcional O-4) depende de otro grupo, así que va al final: hasta entonces las reservas se pueden completar con pago en el hotel.

En todos los bloques: diseño adaptable (RNF-05), errores y estados claros (RNF-09) y pruebas de la lógica nueva.

## Definición de «hecho»

- Funciona de extremo a extremo con los datos de prueba.
- `./mvnw test` y `npm test -- --watch=false` pasan.
- Los cambios del modelo van en una migración nueva (`V3__...`) y en [Diagramas.md](Diagramas.md).
- Los cambios entran en `develop` mediante una rama y un *pull request*.
