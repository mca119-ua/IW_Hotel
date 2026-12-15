-- Catálogo de prueba del Hotel Imperial, tomado de los mockups 1-5: tipos de habitación,
-- habitaciones, salas, periodos de temporada, tarifas, suplementos e instalaciones.
--
-- Migración repetible de Flyway: se ejecuta después de las migraciones V*. Solo carga datos si
-- no hay ningún espacio, así que nunca pisa lo que ya haya.
-- Se carga en local y en la API desplegada (perfil prod). Las cuentas, bloqueos y reservas de
-- prueba están aparte, en db/seed/R__datos_de_prueba.sql, y solo se cargan en local.

DO $$
DECLARE
    hoy   DATE := (now() AT TIME ZONE 'Europe/Madrid')::date;
    anio  INT;
    v_id  BIGINT;
    r     RECORD;
BEGIN
    IF EXISTS (SELECT 1 FROM espacio) THEN
        RAISE NOTICE 'La base de datos ya tiene espacios: no se carga el catálogo de prueba.';
        RETURN;
    END IF;

    -- ───────────── Habitaciones (40, en 4 plantas) ─────────────
    INSERT INTO tipo_habitacion (nombre, descripcion) VALUES
        ('Doble vista jardín',          'Habitación doble tranquila con vistas al jardín.'),
        ('Doble vista mar',             'Habitación con cama king, balcón y vistas al mar. Ideal para estancias en pareja.'),
        ('Doble superior con terraza',  'Habitación doble amplia con terraza privada.'),
        ('Suite vista mar',             'Suite con zona de estar y vistas al mar, para dos o tres personas.');

    FOR r IN
        SELECT d.*, h.numero
          FROM (VALUES
                ('Doble vista jardín',         ARRAY[101,102,103,104,105,106,107,108,117,118,201,202,203,204,301,302,303,304], 2, 'Jardín',  24),
                ('Doble vista mar',            ARRAY[210,214,215,216,221,222,305,306,307,401,402,403,404],                     2, 'Mar',     28),
                ('Doble superior con terraza', ARRAY[308,312,314,405,406,407,408],                                             2, 'Terraza', 34),
                ('Suite vista mar',            ARRAY[419,420],                                                                 3, 'Mar',     52)
               ) AS d(tipo, numeros, plazas, vistas, superficie)
         CROSS JOIN LATERAL unnest(d.numeros) AS h(numero)
         ORDER BY h.numero
    LOOP
        INSERT INTO espacio (tipo) VALUES ('HABITACION') RETURNING id INTO v_id;
        INSERT INTO habitacion (espacio_id, numero, planta, tipo_id, plazas, vistas, superficie_m2)
        SELECT v_id, r.numero, r.numero / 100, t.id, r.plazas, r.vistas, r.superficie
          FROM tipo_habitacion t WHERE t.nombre = r.tipo;
    END LOOP;

    -- ───────────── Salas de conferencias ─────────────
    FOR r IN
        SELECT * FROM (VALUES
            ('Sala Atlántico', 120, 180, 'Nuestra sala más grande, con escenario, para congresos y eventos.',   ARRAY['Proyector 4K','Escenario','Wifi']),
            ('Sala Poniente',   60,  90, 'Sala luminosa para reuniones y formación, con proyector y pizarra.',  ARRAY['Proyector','Pizarra','Climatización']),
            ('Sala Mirador',    20,  35, 'Sala de juntas para reuniones reducidas.',                            ARRAY['Pantalla','Mesa de juntas'])
        ) AS d(nombre, aforo, superficie, descripcion, equipamiento)
    LOOP
        INSERT INTO espacio (tipo) VALUES ('SALA') RETURNING id INTO v_id;
        INSERT INTO sala (espacio_id, nombre, aforo, descripcion, superficie_m2)
        VALUES (v_id, r.nombre, r.aforo, r.descripcion, r.superficie);
        INSERT INTO sala_equipamiento (sala_id, nombre) SELECT v_id, unnest(r.equipamiento);
    END LOOP;

    -- ───────────── Periodos de temporada (del año pasado a dentro de dos años) ─────────────
    -- Las tres temporadas (baja, media y alta) las crea la migración V4.
    -- Los mockups no asignan nivel del 1 al 9 de enero: se toma temporada media.
    FOR anio IN extract(year FROM hoy)::int - 1 .. extract(year FROM hoy)::int + 2 LOOP
        INSERT INTO temporada_periodo (temporada_id, fecha_inicio, fecha_fin)
        SELECT t.id, p.inicio, p.fin
          FROM (VALUES
                ('MEDIA', make_date(anio, 1, 1),  make_date(anio, 1, 9)),
                ('BAJA',  make_date(anio, 1, 10), make_date(anio, 3, 31)),
                ('MEDIA', make_date(anio, 4, 1),  make_date(anio, 6, 30)),
                ('ALTA',  make_date(anio, 7, 1),  make_date(anio, 8, 31)),
                ('MEDIA', make_date(anio, 9, 1),  make_date(anio, 12, 31))
               ) AS p(nivel, inicio, fin)
          JOIN temporada t ON t.nivel = p.nivel::nivel_temporada;
    END LOOP;

    -- ───────────── Tarifas: por tipo de habitación o sala, y temporada ─────────────
    -- Habitaciones: por noche, según el tipo y la temporada.
    INSERT INTO tarifa (temporada_id, tipo_habitacion_id, precio)
    SELECT te.id, t.id, p.precio
      FROM tipo_habitacion t
      JOIN (VALUES
            ('Doble vista jardín',         'BAJA',  75), ('Doble vista jardín',         'MEDIA',  95), ('Doble vista jardín',         'ALTA', 125),
            ('Doble vista mar',            'BAJA',  95), ('Doble vista mar',            'MEDIA', 120), ('Doble vista mar',            'ALTA', 155),
            ('Doble superior con terraza', 'BAJA', 120), ('Doble superior con terraza', 'MEDIA', 150), ('Doble superior con terraza', 'ALTA', 190),
            ('Suite vista mar',            'BAJA', 190), ('Suite vista mar',            'MEDIA', 240), ('Suite vista mar',            'ALTA', 310)
           ) AS p(tipo, nivel, precio) ON p.tipo = t.nombre
      JOIN temporada te ON te.nivel = p.nivel::nivel_temporada;

    -- Salas: por hora. Los mockups dan un único precio, igual en las tres temporadas.
    INSERT INTO tarifa (temporada_id, sala_id, precio)
    SELECT te.id, s2.espacio_id, p.precio
      FROM sala s2
      JOIN (VALUES ('Sala Atlántico', 60), ('Sala Poniente', 40), ('Sala Mirador', 20)) AS p(nombre, precio)
        ON p.nombre = s2.nombre
     CROSS JOIN temporada te;

    -- ───────────── Suplementos ─────────────
    INSERT INTO suplemento (ambito, nombre, precio, unidad) VALUES
        ('HABITACION', 'Solo alojamiento',        0, 'NOCHE'),
        ('HABITACION', 'Alojamiento y desayuno', 24, 'NOCHE'),
        ('HABITACION', 'Media pensión',          60, 'NOCHE'),
        ('HABITACION', 'Pensión completa',       96, 'NOCHE'),
        ('SALA',       'Solo sala',               0, 'HORA'),
        ('SALA',       'Con cátering',           12, 'PERSONA'),
        ('SALA',       'Con asistentes',         25, 'HORA');

    INSERT INTO sala_suplemento (sala_id, suplemento_id)
    SELECT s2.espacio_id, su.id FROM sala s2 CROSS JOIN suplemento su WHERE su.ambito = 'SALA';

    -- ───────────── Instalaciones del escaparate ─────────────
    INSERT INTO instalacion (nombre, descripcion, horario, acceso, orden, activa) VALUES
        ('Recepción 24 horas',  'Check-in desde las 15:00 y check-out hasta las 12:00. Consigna de equipaje gratuita.',
            'Abierta todo el día', 'PUBLICO', 1, TRUE),
        ('Restaurante Imperial', 'Desayuno buffet para clientes alojados; carta y menús abiertos al público.',
            'Todos los días 7:30 – 23:00', 'PUBLICO', 2, TRUE),
        ('Gimnasio y spa',       'Gimnasio incluido para clientes. Masajes y circuito de spa con reserva y suplemento.',
            'Todos los días 7:00 – 22:00', 'SOLO_ALOJADOS', 3, TRUE),
        ('Terraza panorámica',   'Bar con vistas a la ciudad, abierto también a no alojados.',
            'Abierta de abril a octubre', 'PUBLICO', 4, FALSE),   -- oculta fuera de temporada
        ('Aparcamiento propio',  'Plazas cubiertas y puntos de carga para vehículo eléctrico. 18 € / día.',
            'Abierto todo el día', 'PUBLICO', 5, TRUE);

    -- Foto provisional (frontend/public/img/sin-foto.svg); abajo se cambia por la real si la hay
    INSERT INTO foto (espacio_id, url, principal) SELECT id, '/img/sin-foto.svg', TRUE FROM espacio;
    INSERT INTO foto (instalacion_id, url, principal) SELECT id, '/img/sin-foto.svg', TRUE FROM instalacion;
END $$;

-- ───────────── Fotos reales (frontend/public/img/catalogo) ─────────────
-- Fuera del bloque anterior para que también llegue a las bases de datos que ya tienen el
-- catálogo. Solo cambia las fotos provisionales: las que haya subido el webmaster no se tocan.
UPDATE foto f
   SET url = m.url
  FROM habitacion h
  JOIN tipo_habitacion t ON t.id = h.tipo_id
  JOIN (VALUES
        ('Doble vista jardín',         '/img/catalogo/doble-vista-jardin.jpg'),
        ('Doble vista mar',            '/img/catalogo/doble-vista-mar.jpg'),
        ('Doble superior con terraza', '/img/catalogo/doble-superior-terraza.jpg'),
        ('Suite vista mar',            '/img/catalogo/suite-vista-mar.jpg')
       ) AS m(tipo, url) ON m.tipo = t.nombre
 WHERE f.espacio_id = h.espacio_id
   AND f.url = '/img/sin-foto.svg';

UPDATE foto f
   SET url = m.url
  FROM sala s
  JOIN (VALUES
        ('Sala Atlántico', '/img/catalogo/sala-atlantico.jpg'),
        ('Sala Poniente',  '/img/catalogo/sala-poniente.jpg'),
        ('Sala Mirador',   '/img/catalogo/sala-mirador.jpg')
       ) AS m(nombre, url) ON m.nombre = s.nombre
 WHERE f.espacio_id = s.espacio_id
   AND f.url = '/img/sin-foto.svg';

UPDATE foto f
   SET url = m.url
  FROM instalacion i
  JOIN (VALUES
        ('Recepción 24 horas',   '/img/catalogo/recepcion.jpg'),
        ('Restaurante Imperial', '/img/catalogo/restaurante.jpg'),
        ('Gimnasio y spa',       '/img/catalogo/gimnasio.jpg'),
        ('Terraza panorámica',   '/img/catalogo/terraza-panoramica.jpg'),
        ('Aparcamiento propio',  '/img/catalogo/aparcamiento.jpg')
       ) AS m(nombre, url) ON m.nombre = i.nombre
 WHERE f.instalacion_id = i.id
   AND f.url = '/img/sin-foto.svg';

-- Fotos de galería de las habitaciones (baño y balcón), detrás de la principal.
-- Solo se añaden si la habitación aún no las tiene.
INSERT INTO foto (espacio_id, url, orden, principal)
SELECT h.espacio_id, m.url, m.orden, FALSE
  FROM habitacion h
  JOIN tipo_habitacion t ON t.id = h.tipo_id
  JOIN (VALUES
        ('Doble vista jardín',         '/img/catalogo/bano.jpg',             1),
        ('Doble vista mar',            '/img/catalogo/balcon-vista-mar.jpg', 1),
        ('Doble vista mar',            '/img/catalogo/bano.jpg',             2),
        ('Doble superior con terraza', '/img/catalogo/bano.jpg',             1),
        ('Suite vista mar',            '/img/catalogo/balcon-vista-mar.jpg', 1),
        ('Suite vista mar',            '/img/catalogo/bano.jpg',             2)
       ) AS m(tipo, url, orden) ON m.tipo = t.nombre
 WHERE NOT EXISTS (SELECT 1 FROM foto f WHERE f.espacio_id = h.espacio_id AND f.url = m.url);
