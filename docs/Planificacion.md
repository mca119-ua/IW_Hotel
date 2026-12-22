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

| Tarea | Casos de uso y requisitos | Estado | *Pull requests* |
|---|---|---|---|
| Web pública (maqueta o real): portada, habitaciones, salas, instalaciones y contacto | CU-01, CU-20 · RF-12, RF-18, RF-29, RF-30 | Hecho | [#32](https://github.com/mca119-ua/IW_Hotel/pull/32), [#34](https://github.com/mca119-ua/IW_Hotel/pull/34), [#53](https://github.com/mca119-ua/IW_Hotel/pull/53), [#56](https://github.com/mca119-ua/IW_Hotel/pull/56), [#57](https://github.com/mca119-ua/IW_Hotel/pull/57), [#60](https://github.com/mca119-ua/IW_Hotel/pull/60) |
| Inicio y cierre de sesión | CU-03 · RF-10, RNF-07 | Hecho | [#27](https://github.com/mca119-ua/IW_Hotel/pull/27), [#28](https://github.com/mca119-ua/IW_Hotel/pull/28), [#58](https://github.com/mca119-ua/IW_Hotel/pull/58) |
| Registro y activación de la cuenta mediante enlace | CU-02, CU-17 · RF-06, RF-21, RNF-08 | Hecho | [#49](https://github.com/mca119-ua/IW_Hotel/pull/49), [#50](https://github.com/mca119-ua/IW_Hotel/pull/50), [#51](https://github.com/mca119-ua/IW_Hotel/pull/51), [#52](https://github.com/mca119-ua/IW_Hotel/pull/52) |
| Control de acceso por roles y paso de la web pública a la privada | RF-03, RNF-02, RNF-04 | Hecho | [#29](https://github.com/mca119-ua/IW_Hotel/pull/29) |
| API REST documentada: catálogo, mantenimiento del webmaster, disponibilidad con precio y token JWT ([API.md](API.md)) | CU-04, CU-11 · RF-01, RF-02, RF-04, RF-08, RF-11, RF-16, RF-17, RF-19, RF-20, RF-27 a RF-29, RF-41, RNF-07 | Hecho | [#3](https://github.com/mca119-ua/IW_Hotel/pull/3), [#4](https://github.com/mca119-ua/IW_Hotel/pull/4) |

## Sprint 5 (del 8 al 22 de diciembre): bloques funcionales

El orden siguió las dependencias: cada bloque usa lo construido en los anteriores. Todos están hechos y fusionados en `develop`.

| Orden | Bloque | Casos de uso y requisitos | Estado | *Pull requests* |
|---|---|---|---|---|
| 1 | Disponibilidad y precios: búsqueda y cálculo de tarifas | CU-04 · RF-01, RF-02, RF-04, RF-16, RF-17, RF-19, RF-20 | Hecho | [#3](https://github.com/mca119-ua/IW_Hotel/pull/3), [#5](https://github.com/mca119-ua/IW_Hotel/pull/5), [#34](https://github.com/mca119-ua/IW_Hotel/pull/34) |
| 2 | Reserva web con pago en el hotel | CU-05 · RF-14, RF-22, RF-24, RF-39 a RF-42 | Hecho | [#45](https://github.com/mca119-ua/IW_Hotel/pull/45), [#48](https://github.com/mca119-ua/IW_Hotel/pull/48), [#75](https://github.com/mca119-ua/IW_Hotel/pull/75), [#76](https://github.com/mca119-ua/IW_Hotel/pull/76) |
| 3 | Recepción: panel del día, reservas, clientes y bloqueos | CU-06 a CU-10, CU-21, CU-22 · RF-05, RF-07, RF-13, RF-26, RF-36, RF-37 | Hecho | [#54](https://github.com/mca119-ua/IW_Hotel/pull/54), [#55](https://github.com/mca119-ua/IW_Hotel/pull/55), [#59](https://github.com/mca119-ua/IW_Hotel/pull/59) |
| 4 | Área de cliente: mis reservas, modificar o cancelar, perfil y sesiones | CU-15, CU-16, CU-18, CU-19 · RF-25, RF-31 a RF-35, RNF-06 | Hecho | [#46](https://github.com/mca119-ua/IW_Hotel/pull/46), [#47](https://github.com/mca119-ua/IW_Hotel/pull/47), [#78](https://github.com/mca119-ua/IW_Hotel/pull/78) |
| 5 | Webmaster: mantenimiento de entidades | CU-11 · RF-08, RF-11, RF-27, RF-28 | Hecho | [#81](https://github.com/mca119-ua/IW_Hotel/pull/81), [#82](https://github.com/mca119-ua/IW_Hotel/pull/82), [#83](https://github.com/mca119-ua/IW_Hotel/pull/83), [#86](https://github.com/mca119-ua/IW_Hotel/pull/86), [#87](https://github.com/mca119-ua/IW_Hotel/pull/87) |
| 6 | Webmaster: informes y exportación | CU-12 a CU-14 · RF-09, RF-38 | Hecho | [#72](https://github.com/mca119-ua/IW_Hotel/pull/72), [#84](https://github.com/mca119-ua/IW_Hotel/pull/84) |
| 7 | Pago con el TPVV de otro grupo (Pasa la Pasta) | CU-05 · RF-15, RF-23 · O-4 | Hecho | [#79](https://github.com/mca119-ua/IW_Hotel/pull/79), [#80](https://github.com/mca119-ua/IW_Hotel/pull/80) |

En todos los bloques: diseño adaptable (RNF-05), errores y estados claros (RNF-09) y pruebas de la lógica nueva.

## Definición de «hecho»

- Funciona de extremo a extremo con los datos de prueba.
- `./mvnw test` y `npm test -- --watch=false` pasan.
- Los cambios del modelo van en una migración nueva (la siguiente a la última, hoy `V9__...`) y en [Diagramas.md](Diagramas.md).
- Los cambios entran en `develop` mediante una rama y un *pull request*.
