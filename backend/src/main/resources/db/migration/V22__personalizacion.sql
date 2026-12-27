-- =============================================================================
-- V22 · Personalización (RF-42): colores, marcos, títulos y emblemas que el hijo gana al subir de
-- nivel o con un logro y se equipa en «Yo». Solo cambian cómo se ve: no dan dinero ni puntos.
-- =============================================================================

CREATE TABLE adorno (
    codigo                  VARCHAR(40)  PRIMARY KEY,
    tipo                    VARCHAR(10)  NOT NULL CHECK (tipo IN ('COLOR', 'MARCO', 'TITULO', 'EMBLEMA')),
    nombre                  VARCHAR(60)  NOT NULL,
    orden                   SMALLINT     NOT NULL,
    -- Se gana con un nivel o con un logro, nunca con las dos cosas.
    nivel_minimo            SMALLINT     CHECK (nivel_minimo >= 1),
    logro_codigo            VARCHAR(40)  REFERENCES logro(codigo),
    CHECK ((nivel_minimo IS NULL) <> (logro_codigo IS NULL))
);

-- Lo equipado va en el propio miembro (uno de cada tipo, o ninguno).
ALTER TABLE miembro
    ADD COLUMN color   VARCHAR(40) REFERENCES adorno(codigo),
    ADD COLUMN marco   VARCHAR(40) REFERENCES adorno(codigo),
    ADD COLUMN titulo  VARCHAR(40) REFERENCES adorno(codigo),
    ADD COLUMN emblema VARCHAR(40) REFERENCES adorno(codigo);

INSERT INTO adorno (codigo, tipo, nombre, orden, nivel_minimo, logro_codigo) VALUES
    ('COLOR_CIELO',      'COLOR',   'Cielo',                   1, 1,    NULL),
    ('COLOR_MENTA',      'COLOR',   'Menta',                   2, 2,    NULL),
    ('COLOR_MANDARINA',  'COLOR',   'Mandarina',               3, 3,    NULL),
    ('COLOR_LAVANDA',    'COLOR',   'Lavanda',                 4, 4,    NULL),
    ('COLOR_FRESA',      'COLOR',   'Fresa',                   5, 5,    NULL),
    ('COLOR_ORO',        'COLOR',   'Oro',                     6, NULL, 'AHORRADOR_CONSTANTE'),
    ('MARCO_MADERA',     'MARCO',   'Madera',                  1, 2,    NULL),
    ('MARCO_PLATA',      'MARCO',   'Plata',                   2, 4,    NULL),
    ('MARCO_ORO',        'MARCO',   'Oro',                     3, 6,    NULL),
    ('MARCO_CORAZON',    'MARCO',   'Corazones',               4, NULL, 'PRIMERA_DONACION'),
    ('MARCO_ESTRELLAS',  'MARCO',   'Estrellas',               5, NULL, 'PRIMERA_META'),
    ('TITULO_APRENDIZ',  'TITULO',  'Aprendiz del dinero',     1, 1,    NULL),
    ('TITULO_EXPERTO',   'TITULO',  'Mano experta',            2, 5,    NULL),
    ('TITULO_AHORRO',    'TITULO',  'Pro del ahorro',          3, NULL, 'PRIMERA_META'),
    ('TITULO_GANGAS',    'TITULO',  'Cazagangas',              4, NULL, 'OJO_COMPRADOR'),
    ('TITULO_SOLIDARIO', 'TITULO',  'Corazón solidario',       5, NULL, 'PRIMERA_DONACION'),
    ('TITULO_NEGOCIO',   'TITULO',  'Espíritu emprendedor',    6, NULL, 'PRIMER_SERVICIO'),
    ('TITULO_CURIOSO',   'TITULO',  'Mente curiosa',           7, NULL, 'MENTE_CURIOSA'),
    ('TITULO_PLAN',      'TITULO',  'Maestría del presupuesto', 8, NULL, 'CUATRO_SEMANAS_PRESUPUESTO'),
    ('TITULO_PACIENCIA', 'TITULO',  'Paciencia de oro',        9, NULL, 'ESPERA_CUMPLIDA'),
    ('EMBLEMA_BELLOTA',  'EMBLEMA', 'Bellota',                 1, 1,    NULL),
    ('EMBLEMA_ESTRELLA', 'EMBLEMA', 'Estrella',                2, 3,    NULL),
    ('EMBLEMA_COHETE',   'EMBLEMA', 'Cohete',                  3, 5,    NULL),
    ('EMBLEMA_CORONA',   'EMBLEMA', 'Corona',                  4, 8,    NULL),
    ('EMBLEMA_TROFEO',   'EMBLEMA', 'Trofeo',                  5, NULL, 'PRIMERA_META'),
    ('EMBLEMA_BOMBILLA', 'EMBLEMA', 'Bombilla',                6, NULL, 'MENTE_CURIOSA'),
    ('EMBLEMA_PLANTA',   'EMBLEMA', 'Planta',                  7, NULL, 'PRIMER_INTERES');
