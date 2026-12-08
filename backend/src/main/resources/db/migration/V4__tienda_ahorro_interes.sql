-- =============================================================================
-- V4 · Iteración 3: tienda (RF-14..16, RF-35..37), huchas (RF-18) e interés (RF-19)
--
-- Las tablas son las de las secciones 4 y 6 de docs/diseno/esquema.sql, copiadas
-- tal cual. Quedan para la iteración 4 regla_paga (paga periódica) y
-- regla_inflacion (inflación de la tienda), que no se usan todavía.
--
-- Las huchas no necesitan tablas nuevas: son cuentas de tipo HUCHA (V1) con sus
-- columnas meta, fecha_objetivo, bloqueada_hasta e icono.
-- =============================================================================

-- -----------------------------------------------------------------------------
-- Interés de las huchas (RF-19) y registro de liquidaciones periódicas
-- -----------------------------------------------------------------------------

-- Una regla de interés por familia. Tipo en puntos básicos por periodo
-- (200 pb = 2 % semanal). Interés = floor(base * tipo_pb / 10000).
CREATE TABLE regla_interes (
    familia_id              BIGINT       PRIMARY KEY REFERENCES familia(id) ON DELETE CASCADE,
    tipo_pb                 INTEGER      NOT NULL CHECK (tipo_pb BETWEEN 1 AND 10000),
    modalidad               VARCHAR(10)  NOT NULL CHECK (modalidad IN ('SIMPLE', 'COMPUESTO')),
    periodicidad            periodicidad NOT NULL,
    activa                  BOOLEAN      NOT NULL DEFAULT TRUE,
    -- Desde cuándo está activa (nuevo respecto al diseño): solo se liquidan los
    -- periodos que empiezan después, para no pagar una semana ya pasada en la
    -- que la regla no existía.
    activa_desde            TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Registro de cada ejecución periódica. La restricción UNIQUE impide pagar dos
-- veces la misma paga o el mismo interés si el servidor se reinicia.
CREATE TABLE liquidacion (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id              BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    tipo                    VARCHAR(20)  NOT NULL CHECK (tipo IN (
                                'PAGA', 'INTERES', 'CIERRE_PRESUPUESTO', 'DESBLOQUEO_HUCHA')),
    referencia_id           BIGINT       NOT NULL,   -- hijo, hucha o presupuesto
    periodo                 DATE         NOT NULL,   -- inicio de la semana o del mes
    ejecutada_en            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT liquidacion_periodo_uq UNIQUE (tipo, referencia_id, periodo)
);
CREATE INDEX liquidacion_familia_idx ON liquidacion(familia_id);

-- -----------------------------------------------------------------------------
-- Tienda, compras y dinero real (RF-14..16, RF-35, RF-36)
-- -----------------------------------------------------------------------------

CREATE TABLE plantilla_recompensa (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre                  VARCHAR(80)  NOT NULL,
    tipo                    VARCHAR(12)  NOT NULL CHECK (tipo IN ('REGALO', 'DINERO_REAL', 'ACTIVIDAD')),
    precio_sugerido         BIGINT       NOT NULL CHECK (precio_sugerido > 0),
    icono                   VARCHAR(40)  NOT NULL DEFAULT 'recompensa'
);

CREATE TABLE recompensa (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id              BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    nombre                  VARCHAR(80)  NOT NULL,
    descripcion             VARCHAR(500),
    tipo                    VARCHAR(12)  NOT NULL CHECK (tipo IN ('REGALO', 'DINERO_REAL', 'ACTIVIDAD')),
    categoria_id            BIGINT       NOT NULL REFERENCES categoria(id),
    precio                  BIGINT       NOT NULL CHECK (precio > 0),  -- en monedas
    existencias             INTEGER      CHECK (existencias >= 0),    -- NULL = ilimitadas
    icono                   VARCHAR(40)  NOT NULL DEFAULT 'recompensa',
    creada_por              BIGINT       NOT NULL REFERENCES miembro(id) DEFERRABLE INITIALLY DEFERRED,
    creada_en               TIMESTAMPTZ  NOT NULL DEFAULT now(),
    archivada_en            TIMESTAMPTZ,
    CONSTRAINT recompensa_familia_uq UNIQUE (familia_id, id)
);
CREATE INDEX recompensa_categoria_idx ON recompensa(categoria_id);

-- Historial de precios: lo usan la inflación (RF-17) y, más adelante, la oferta
-- y la demanda (RF-39), y permite dibujar cómo ha subido un precio.
CREATE TABLE precio_recompensa (
    recompensa_id           BIGINT       NOT NULL REFERENCES recompensa(id) ON DELETE CASCADE,
    desde                   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    precio                  BIGINT       NOT NULL CHECK (precio > 0),
    motivo                  VARCHAR(20)  NOT NULL CHECK (motivo IN ('ALTA', 'EDICION', 'INFLACION', 'DEMANDA')),
    PRIMARY KEY (recompensa_id, desde)
);

CREATE TABLE compra (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id              BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    recompensa_id           BIGINT       NOT NULL,
    hijo_id                 BIGINT       NOT NULL,
    precio_pagado           BIGINT       NOT NULL CHECK (precio_pagado > 0),
    estado                  VARCHAR(12)  NOT NULL DEFAULT 'PEDIDA' CHECK (estado IN (
                                'PEDIDA', 'ENTREGADA', 'CANCELADA')),
    movimiento_id           BIGINT       NOT NULL UNIQUE REFERENCES movimiento(id),
    devolucion_id           BIGINT       UNIQUE REFERENCES movimiento(id),
    pedida_en               TIMESTAMPTZ  NOT NULL DEFAULT now(),
    resuelta_por            BIGINT       REFERENCES miembro(id) DEFERRABLE INITIALLY DEFERRED,
    resuelta_en             TIMESTAMPTZ,
    version                 INTEGER      NOT NULL DEFAULT 0,   -- bloqueo optimista
    CONSTRAINT cancelada_con_devolucion CHECK ((estado = 'CANCELADA') = (devolucion_id IS NOT NULL)),
    CONSTRAINT compra_recompensa_fk FOREIGN KEY (familia_id, recompensa_id)
        REFERENCES recompensa(familia_id, id),
    CONSTRAINT compra_hijo_fk FOREIGN KEY (familia_id, hijo_id)
        REFERENCES miembro(familia_id, id),
    CONSTRAINT compra_familia_uq UNIQUE (familia_id, id)
);
CREATE INDEX compra_hijo_idx ON compra(hijo_id, pedida_en DESC);
CREATE INDEX compra_recompensa_idx ON compra(recompensa_id);

-- "Debes X € a [hijo]" (RF-36). La app no mueve dinero real: solo lo recuerda.
CREATE TABLE pago_pendiente (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id              BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    hijo_id                 BIGINT       NOT NULL,
    importe_centimos        BIGINT       NOT NULL CHECK (importe_centimos > 0),
    origen                  VARCHAR(10)  NOT NULL CHECK (origen IN ('CANJE', 'COMPRA')),
    compra_id               BIGINT,
    movimiento_id           BIGINT       NOT NULL UNIQUE REFERENCES movimiento(id),
    estado                  VARCHAR(10)  NOT NULL DEFAULT 'PENDIENTE' CHECK (estado IN ('PENDIENTE', 'PAGADO')),
    creado_en               TIMESTAMPTZ  NOT NULL DEFAULT now(),
    pagado_por              BIGINT       REFERENCES miembro(id) DEFERRABLE INITIALLY DEFERRED,
    pagado_en               TIMESTAMPTZ,
    version                 INTEGER      NOT NULL DEFAULT 0,   -- bloqueo optimista
    CONSTRAINT compra_enlazada CHECK ((origen = 'COMPRA') = (compra_id IS NOT NULL)),
    CONSTRAINT pago_pendiente_hijo_fk FOREIGN KEY (familia_id, hijo_id)
        REFERENCES miembro(familia_id, id),
    CONSTRAINT pago_pendiente_compra_fk FOREIGN KEY (familia_id, compra_id)
        REFERENCES compra(familia_id, id)
);
CREATE INDEX pago_pendiente_hijo_idx ON pago_pendiente(hijo_id);
CREATE INDEX pago_pendiente_familia_idx ON pago_pendiente(familia_id) WHERE estado = 'PENDIENTE';

INSERT INTO plantilla_recompensa (nombre, tipo, precio_sugerido, icono) VALUES
    ('Helado',                          'REGALO',      20,  'helado'),
    ('Sobre de cromos',                 'REGALO',      15,  'cromos'),
    ('30 minutos extra de consola',     'ACTIVIDAD',   25,  'mando'),
    ('Elegir la cena del viernes',      'ACTIVIDAD',   30,  'pizza'),
    ('Ir al cine',                      'ACTIVIDAD',   120, 'entrada'),
    ('5 € en mano',                     'DINERO_REAL', 50,  'euro');
