-- =============================================================================
-- V5: las plantillas de recompensa dicen su categoría y, si son de dinero real,
-- su importe en euros; las categorías comunes tienen un código estable.
--
-- Hasta ahora la app adivinaba la categoría de una plantilla por su tipo y por
-- el nombre de la categoría, y "5 € en mano" costaba 50 monedas aunque la
-- familia usara otro tipo de cambio. El servidor buscaba "Dinero real" por su
-- nombre. Con esto ninguno de los dos depende de un texto.
-- =============================================================================

ALTER TABLE categoria
    ADD COLUMN codigo VARCHAR(20) UNIQUE,
    ADD CONSTRAINT codigo_solo_comunes CHECK (codigo IS NULL OR familia_id IS NULL);

UPDATE categoria SET codigo = c.codigo
FROM (VALUES ('Chuches y caprichos', 'CAPRICHOS'),
             ('Juguetes y juegos',   'JUGUETES'),
             ('Ocio y actividades',  'OCIO'),
             ('Tecnología',          'TECNOLOGIA'),
             ('Ropa',                'ROPA'),
             ('Regalos para otros',  'REGALOS'),
             ('Dinero real',         'DINERO_REAL'),
             ('Otros',               'OTROS')) AS c(nombre, codigo)
WHERE categoria.familia_id IS NULL AND categoria.nombre = c.nombre;

ALTER TABLE plantilla_recompensa
    ADD COLUMN categoria_id BIGINT REFERENCES categoria(id),
    -- Solo en las de dinero real: el precio en monedas sale del tipo de cambio de cada familia.
    ADD COLUMN precio_euros NUMERIC(8, 2) CHECK (precio_euros > 0);

UPDATE plantilla_recompensa p SET categoria_id = c.id
FROM (VALUES ('Helado',                      'CAPRICHOS'),
             ('Sobre de cromos',             'JUGUETES'),
             ('30 minutos extra de consola', 'OCIO'),
             ('Elegir la cena del viernes',  'OCIO'),
             ('Ir al cine',                  'OCIO'),
             ('5 € en mano',                 'DINERO_REAL')) AS v(nombre, codigo)
JOIN categoria c ON c.codigo = v.codigo
WHERE p.nombre = v.nombre;

UPDATE plantilla_recompensa SET precio_euros = 5.00 WHERE nombre = '5 € en mano';

ALTER TABLE plantilla_recompensa
    ALTER COLUMN categoria_id SET NOT NULL,
    ADD CONSTRAINT euros_solo_dinero_real CHECK ((tipo = 'DINERO_REAL') = (precio_euros IS NOT NULL));
