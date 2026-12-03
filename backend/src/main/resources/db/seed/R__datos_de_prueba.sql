-- Datos de prueba (seeds) del Hotel Imperial, tomados de los mockups 1-5: cuentas, bloqueos,
-- reservas, pagos y mensajes de contacto. Solo se cargan en local, nunca en la API desplegada.
-- El catálogo (habitaciones, salas, tarifas...) está en db/catalogo/R__catalogo_de_prueba.sql,
-- que Flyway ejecuta antes que este fichero.
--
-- Migración repetible de Flyway: se ejecuta después de las migraciones V*.
-- Solo carga datos si la tabla usuario está vacía, así que nunca pisa lo que ya haya.
-- Si cambias este fichero, recarga la base de datos desde cero:
--     docker compose down -v && docker compose up -d
--
-- Las fechas de reservas y bloqueos son relativas al día de la carga, para que siempre
-- haya llegadas, salidas y clientes alojados «hoy».
-- Todos los correos usan dominios reservados (example.com / .example): no llegan a nadie.

CREATE EXTENSION IF NOT EXISTS pgcrypto;  -- crypt() genera hashes BCrypt compatibles con Spring Security

DO $$
DECLARE
    hoy        DATE   := (now() AT TIME ZONE 'Europe/Madrid')::date;
    clave      TEXT;
    v_id       BIGINT;
    v_recep    BIGINT;
    r          RECORD;
    s          RECORD;
    v_inicio   TIMESTAMPTZ;
    v_fin      TIMESTAMPTZ;
    v_creada   TIMESTAMPTZ;
    v_cancelada TIMESTAMPTZ;
    v_horas    INT;
    v_noches   INT;
    v_espacio  BIGINT;
    v_cliente  BIGINT;
    v_precio   NUMERIC(10,2);
    v_cantidad INT;
    v_total    NUMERIC(10,2);
    n          INT := 0;
BEGIN
    IF EXISTS (SELECT 1 FROM usuario) THEN
        RAISE NOTICE 'La base de datos ya tiene usuarios: no se cargan los datos de prueba.';
        RETURN;
    END IF;

    -- ───────────── Usuarios ─────────────
    -- Contraseña de todas las cuentas con acceso: Imperial2026!
    clave := crypt('Imperial2026!', gen_salt('bf', 10));

    INSERT INTO usuario (nombre, apellidos, email, telefono, rol, estado, email_confirmado, password_hash)
    VALUES
        ('Elena',    'Ortiz',          'elena.ortiz@hotelimperial.example', NULL,              'WEBMASTER', 'ACTIVO',               TRUE,  clave),
        ('María',    'Gil',            'maria.gil@hotelimperial.example',   NULL,              'RECEPCION', 'ACTIVO',               TRUE,  clave),
        ('Carlos',   'Díaz',           'carlos.diaz@hotelimperial.example', NULL,              'RECEPCION', 'PENDIENTE_ACTIVACION', FALSE, NULL),
        ('Lucía',    'Martínez Soler', 'lucia.martinez@example.com',        '+34 612 345 678', 'CLIENTE',   'ACTIVO',               TRUE,  clave),
        ('Marcos',   'Ibáñez Ferrer',  'marcos.ibanez@example.com',         '+34 655 123 987', 'CLIENTE',   'ACTIVO',               TRUE,  clave),
        ('Ana',      'Ruiz Pastor',    'ana.ruiz@example.com',              '+34 655 321 987', 'CLIENTE',   'PENDIENTE_ACTIVACION', FALSE, NULL),
        ('Carmen',   'Vidal Sanz',     'carmen.vidal@example.com',          '+34 633 210 456', 'CLIENTE',   'ACTIVO',               TRUE,  clave),
        ('Rafael',   'Soler Gil',      'rafael.soler@example.com',          '+34 644 987 123', 'CLIENTE',   'ACTIVO',               TRUE,  clave),
        ('Santiago', 'Ferrer Mora',    'santiago.ferrer@example.com',       '+34 677 456 789', 'CLIENTE',   'ACTIVO',               TRUE,  clave),
        ('Pablo',    'Gómez Lara',     'pablo.gomez@example.com',           '+34 698 112 233', 'CLIENTE',   'ACTIVO',               TRUE,  clave),
        ('Pablo',    'Rey',            'pablo.rey@example.com',             NULL,              'CLIENTE',   'DESACTIVADO',          TRUE,  clave);

    UPDATE usuario
       SET fecha_nacimiento = DATE '1991-09-08', nacionalidad = 'Española', pais_residencia = 'España',
           codigo_postal = '03600', ciudad = 'Elda'
     WHERE email = 'lucia.martinez@example.com';

    SELECT id INTO v_recep FROM usuario WHERE email = 'maria.gil@hotelimperial.example';

    -- ───────────── Bloqueos activos ─────────────
    INSERT INTO bloqueo (espacio_id, desde, hasta, motivo, creado_por)
    SELECT espacio_id,
           ((hoy - 2) + TIME '00:00') AT TIME ZONE 'Europe/Madrid',
           ((hoy + 4) + TIME '00:00') AT TIME ZONE 'Europe/Madrid',
           'Aire acondicionado', v_recep
      FROM habitacion WHERE numero = 305;

    INSERT INTO bloqueo (espacio_id, desde, hasta, motivo, creado_por)
    SELECT espacio_id,
           (hoy + TIME '00:00') AT TIME ZONE 'Europe/Madrid',
           ((hoy + 20) + TIME '00:00') AT TIME ZONE 'Europe/Madrid',
           'Obras', v_recep
      FROM sala WHERE nombre = 'Sala Mirador';

    -- ───────────── Reservas, suplementos y pagos ─────────────
    -- dia: entrada respecto a hoy · noches: habitaciones · h_ini y h_fin: salas
    -- antelacion: hace cuántos días se creó la reserva
    FOR r IN
        SELECT * FROM (VALUES
            -- email,                       habitación, sala,             dia, noches, h_ini, h_fin, personas, suplemento,                origen,      estado,       método,         pago,          antelacion
            ('lucia.martinez@example.com',  101,  NULL,             -400,    3, NULL, NULL,  2, 'Alojamiento y desayuno', 'WEB',       'CONFIRMADA', 'TARJETA_TPVV', 'PAGADO',      420),
            ('lucia.martinez@example.com',  101,  NULL,              -60,    2, NULL, NULL,  2, 'Solo alojamiento',       'WEB',       'CONFIRMADA', 'TARJETA_TPVV', 'PAGADO',       75),
            ('marcos.ibanez@example.com',   NULL, 'Sala Atlántico',  -20, NULL,   10,   18, 80, 'Solo sala',              'RECEPCION', 'CONFIRMADA', 'EN_HOTEL',     'PAGADO',       35),
            ('pablo.gomez@example.com',     210,  NULL,               -3,    3, NULL, NULL,  2, 'Solo alojamiento',       'WEB',       'CONFIRMADA', 'TARJETA_TPVV', 'PAGADO',       18),
            ('santiago.ferrer@example.com', 105,  NULL,               -2,    2, NULL, NULL,  1, 'Solo alojamiento',       'RECEPCION', 'CONFIRMADA', 'EN_HOTEL',     'PENDIENTE',     9),
            ('carmen.vidal@example.com',    118,  NULL,               -2,    4, NULL, NULL,  2, 'Media pensión',          'WEB',       'CONFIRMADA', 'TARJETA_TPVV', 'PAGADO',       25),
            ('rafael.soler@example.com',    222,  NULL,               -1,    2, NULL, NULL,  1, 'Alojamiento y desayuno', 'RECEPCION', 'CONFIRMADA', 'EN_HOTEL',     'PAGADO',        6),
            ('lucia.martinez@example.com',  214,  NULL,                0,    3, NULL, NULL,  2, 'Alojamiento y desayuno', 'WEB',       'CONFIRMADA', 'TARJETA_TPVV', 'PAGADO',       11),
            ('marcos.ibanez@example.com',   308,  NULL,                0,    3, NULL, NULL,  2, 'Alojamiento y desayuno', 'WEB',       'CONFIRMADA', 'TARJETA_TPVV', 'PAGADO',       10),
            ('ana.ruiz@example.com',        117,  NULL,                0,    1, NULL, NULL,  1, 'Solo alojamiento',       'RECEPCION', 'CONFIRMADA', 'EN_HOTEL',     'PENDIENTE',     1),
            ('marcos.ibanez@example.com',   NULL, 'Sala Poniente',     1, NULL,    9,   13, 35, 'Con cátering',           'WEB',       'CONFIRMADA', 'TARJETA_TPVV', 'PAGADO',        5),
            ('carmen.vidal@example.com',    221,  NULL,                2,    3, NULL, NULL,  2, 'Solo alojamiento',       'WEB',       'CANCELADA',  'TARJETA_TPVV', 'REEMBOLSADO',  14),
            -- pago con tarjeta no completado en 10 minutos: el pago caduca y la reserva se cancela sola
            ('rafael.soler@example.com',    401,  NULL,               10,    2, NULL, NULL,  2, 'Solo alojamiento',       'WEB',       'CANCELADA',  'TARJETA_TPVV', 'CANCELADO',     2),
            ('lucia.martinez@example.com',  420,  NULL,               40,    2, NULL, NULL,  3, 'Pensión completa',       'WEB',       'CONFIRMADA', 'TARJETA_TPVV', 'PAGADO',        3)
        ) AS d(email, habitacion, sala, dia, noches, h_ini, h_fin, personas, suplemento, origen, estado, metodo, pago, antelacion)
    LOOP
        n := n + 1;
        v_creada := now() - make_interval(days => r.antelacion);
        SELECT id INTO STRICT v_cliente FROM usuario WHERE email = r.email;

        IF r.habitacion IS NOT NULL THEN
            SELECT espacio_id INTO STRICT v_espacio FROM habitacion WHERE numero = r.habitacion;
            v_noches := r.noches;
            v_horas  := NULL;
            v_inicio := ((hoy + r.dia) + TIME '15:00') AT TIME ZONE 'Europe/Madrid';
            v_fin    := ((hoy + r.dia + r.noches) + TIME '12:00') AT TIME ZONE 'Europe/Madrid';
            -- Cada noche se cobra a la tarifa de su temporada (RF-16)
            SELECT sum(ta.precio) INTO v_precio
              FROM generate_series(0, v_noches - 1) AS g(i)
              JOIN temporada_periodo tp ON (hoy + r.dia + g.i) BETWEEN tp.fecha_inicio AND tp.fecha_fin
              JOIN habitacion h ON h.espacio_id = v_espacio
              JOIN tarifa ta ON ta.tipo_habitacion_id = h.tipo_id AND ta.temporada_id = tp.temporada_id;
        ELSE
            SELECT espacio_id INTO STRICT v_espacio FROM sala WHERE nombre = r.sala;
            v_noches := NULL;
            v_horas  := r.h_fin - r.h_ini;
            v_inicio := ((hoy + r.dia) + make_time(r.h_ini, 0, 0)) AT TIME ZONE 'Europe/Madrid';
            v_fin    := ((hoy + r.dia) + make_time(r.h_fin, 0, 0)) AT TIME ZONE 'Europe/Madrid';
            SELECT ta.precio * v_horas INTO v_precio
              FROM temporada_periodo tp
              JOIN tarifa ta ON ta.sala_id = v_espacio AND ta.temporada_id = tp.temporada_id
             WHERE (hoy + r.dia) BETWEEN tp.fecha_inicio AND tp.fecha_fin;
        END IF;

        SELECT * INTO STRICT s FROM suplemento WHERE nombre = r.suplemento;
        v_cantidad := CASE s.unidad
                          WHEN 'NOCHE'   THEN v_noches
                          WHEN 'PERSONA' THEN r.personas
                          ELSE v_horas
                      END;
        v_total := v_precio + s.precio * v_cantidad;

        -- Cancelada: por el cliente hace un día, o por el sistema al caducar el pago a los 10 minutos
        v_cancelada := CASE WHEN r.pago = 'CANCELADO' THEN v_creada + INTERVAL '10 minutes'
                            WHEN r.estado = 'CANCELADA' THEN now() - INTERVAL '1 day' END;

        INSERT INTO reserva (localizador, cliente_id, creada_por, espacio_id, origen, estado, inicio, fin,
                             huespedes_o_asistentes, precio_espacio, total, creada_en, cancelada_en,
                             modificada_en)
        VALUES ('IMP-' || to_char(v_creada, 'YYMM') || '-' || lpad(n::text, 4, '0'),
                v_cliente,
                CASE WHEN r.origen = 'WEB' THEN v_cliente ELSE v_recep END,
                v_espacio, r.origen::origen_reserva, r.estado::estado_reserva, v_inicio, v_fin,
                r.personas, v_precio, v_total, v_creada, v_cancelada,
                v_cancelada)
        RETURNING id INTO v_id;

        INSERT INTO reserva_suplemento (reserva_id, suplemento_id, cantidad, precio_unitario)
        VALUES (v_id, s.id, v_cantidad, s.precio);

        -- Con tarjeta, el pago caduca a los 10 minutos de crearse (RF-15)
        INSERT INTO pago (reserva_id, metodo, estado, importe, referencia_tpvv, fecha, caduca_en)
        VALUES (v_id, r.metodo::metodo_pago, r.pago::estado_pago, v_total,
                CASE WHEN r.metodo = 'TARJETA_TPVV' AND r.pago <> 'CANCELADO' THEN 'PRUEBA-' || lpad(n::text, 4, '0') END,
                v_creada,
                CASE WHEN r.metodo = 'TARJETA_TPVV' THEN v_creada + INTERVAL '10 minutes' END);
    END LOOP;

    -- ───────────── Contacto ─────────────
    INSERT INTO mensaje_contacto (nombre, email, mensaje)
    VALUES ('Ana Ruiz', 'ana.ruiz@example.com', '¿El aparcamiento se puede reservar junto con la habitación?');
END $$;
