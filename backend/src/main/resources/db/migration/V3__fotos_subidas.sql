-- V3: las fotos se suben como fichero y su contenido se guarda en la BD (O-1)
-- Diagrama y decisiones del modelo: docs/Diagramas.md

-- Una foto es o bien una imagen estatica de la web (url, p. ej. la foto provisional
-- /img/sin-foto.svg de los datos de prueba) o bien un fichero subido (tipo_mime y tamano).
ALTER TABLE foto ALTER COLUMN url DROP NOT NULL;
ALTER TABLE foto ADD COLUMN tipo_mime    VARCHAR(40);
ALTER TABLE foto ADD COLUMN tamano_bytes INT;
ALTER TABLE foto ADD CONSTRAINT foto_url_o_fichero
    CHECK ((url IS NULL) <> (tipo_mime IS NULL)
       AND (tipo_mime IS NULL) = (tamano_bytes IS NULL)
       AND (tipo_mime IS NULL OR tipo_mime IN ('image/jpeg', 'image/png', 'image/webp'))
       AND (tamano_bytes IS NULL OR tamano_bytes > 0));

-- Contenido de las fotos subidas. Va en su propia tabla para que los listados de fotos
-- no carguen las imagenes; se lee solo al servir una imagen.
CREATE TABLE foto_contenido (
    foto_id BIGINT PRIMARY KEY REFERENCES foto(id) ON DELETE CASCADE,
    datos   BYTEA NOT NULL
);
