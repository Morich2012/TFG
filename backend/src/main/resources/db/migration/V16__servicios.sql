-- =============================================================================
-- V16 · Mis servicios (mecánica SERVICIOS, concepto «emprendimiento»)
--
-- Al revés que las tareas: es el hijo quien ofrece algo que sabe hacer y pone su
-- precio (lavar el coche, 15). Un adulto lo contrata al precio publicado; cuando el
-- hijo dice que lo ha hecho, el adulto lo confirma y se le paga con un movimiento
-- SERVICIO del banco al monedero. Aprende a decidir qué ofrecer y cuánto cobrar:
-- si es caro, no se lo contratan.
--   servicio            el catálogo de cada hijo (se retira, no se borra).
--   contrato_servicio   CONTRATADO → HECHO → PAGADO, o CANCELADO por el adulto.
-- =============================================================================

ALTER TABLE movimiento
    DROP CONSTRAINT movimiento_tipo_check,
    ADD CONSTRAINT movimiento_tipo_check CHECK (tipo IN (
        'RECOMPENSA_TAREA', 'PAGA', 'COMPRA', 'DEVOLUCION_COMPRA', 'AHORRO',
        'RETIRADA_HUCHA', 'INTERES', 'BONIFICACION_BLOQUEO', 'CANJE_EUROS', 'TRANSFERENCIA',
        'AJUSTE_MANUAL', 'CORRECCION', 'RECOMPENSA_RETO', 'DONACION', 'ADELANTO_PAGA',
        'SERVICIO'));

CREATE TABLE servicio (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id      BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    hijo_id         BIGINT       NOT NULL,
    nombre          VARCHAR(80)  NOT NULL CHECK (length(btrim(nombre)) > 0),
    descripcion     VARCHAR(200),
    precio          BIGINT       NOT NULL CHECK (precio BETWEEN 1 AND 1000),
    creado_en       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    retirado_en     TIMESTAMPTZ,
    CONSTRAINT servicio_hijo_fk FOREIGN KEY (familia_id, hijo_id) REFERENCES miembro(familia_id, id) ON DELETE CASCADE,
    CONSTRAINT servicio_familia_uq UNIQUE (familia_id, id)
);
CREATE INDEX servicio_familia_idx ON servicio(familia_id) WHERE retirado_en IS NULL;
CREATE INDEX servicio_hijo_idx ON servicio(hijo_id);

CREATE TABLE contrato_servicio (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id      BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    servicio_id     BIGINT       NOT NULL,
    hijo_id         BIGINT       NOT NULL,
    precio          BIGINT       NOT NULL CHECK (precio > 0),       -- el del momento de contratarlo
    estado          VARCHAR(10)  NOT NULL DEFAULT 'CONTRATADO'
                                 CHECK (estado IN ('CONTRATADO', 'HECHO', 'PAGADO', 'CANCELADO')),
    contratado_por  BIGINT       NOT NULL REFERENCES miembro(id) DEFERRABLE INITIALLY DEFERRED,
    contratado_en   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    hecho_en        TIMESTAMPTZ,
    resuelto_por    BIGINT       REFERENCES miembro(id) DEFERRABLE INITIALLY DEFERRED,
    resuelto_en     TIMESTAMPTZ,
    movimiento_id   BIGINT       UNIQUE REFERENCES movimiento(id),
    CONSTRAINT contrato_pagado CHECK ((estado = 'PAGADO') = (movimiento_id IS NOT NULL)),
    CONSTRAINT contrato_hecho CHECK (estado IN ('CONTRATADO', 'CANCELADO') OR hecho_en IS NOT NULL),
    CONSTRAINT contrato_servicio_fk FOREIGN KEY (familia_id, servicio_id) REFERENCES servicio(familia_id, id) ON DELETE CASCADE,
    CONSTRAINT contrato_hijo_fk FOREIGN KEY (familia_id, hijo_id) REFERENCES miembro(familia_id, id) ON DELETE CASCADE
);
CREATE INDEX contrato_servicio_familia_idx ON contrato_servicio(familia_id, estado);

-- Sentido de SERVICIO: del banco al monedero, como la recompensa de una tarea.
CREATE OR REPLACE FUNCTION movimiento_aplicar_saldos() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    origen   cuenta%ROWTYPE;
    destino  cuenta%ROWTYPE;
    original movimiento%ROWTYPE;
    sentido  TEXT;
    permitido BOOLEAN;
BEGIN
    SELECT * INTO origen  FROM cuenta WHERE id = NEW.cuenta_origen_id;
    SELECT * INTO destino FROM cuenta WHERE id = NEW.cuenta_destino_id;
    IF origen.familia_id <> NEW.familia_id OR destino.familia_id <> NEW.familia_id
       OR origen.cerrada_en IS NOT NULL OR destino.cerrada_en IS NOT NULL THEN
        RAISE EXCEPTION 'Las dos cuentas deben estar abiertas y ser de la familia %', NEW.familia_id
            USING ERRCODE = 'integrity_constraint_violation';
    END IF;

    -- Cada tipo de movimiento va en un sentido fijo entre tipos de cuenta.
    sentido := origen.tipo || '>' || destino.tipo;
    permitido := CASE NEW.tipo
        WHEN 'RECOMPENSA_TAREA'     THEN sentido = 'BANCO>MONEDERO'
        WHEN 'RECOMPENSA_RETO'      THEN sentido = 'BANCO>MONEDERO'
        WHEN 'PAGA'                 THEN sentido IN ('BANCO>MONEDERO', 'BANCO>HUCHA')
        WHEN 'COMPRA'               THEN sentido = 'MONEDERO>BANCO'
        WHEN 'DEVOLUCION_COMPRA'    THEN sentido = 'BANCO>MONEDERO'
        WHEN 'AHORRO'               THEN sentido = 'MONEDERO>HUCHA'
        WHEN 'RETIRADA_HUCHA'       THEN sentido = 'HUCHA>MONEDERO'
        WHEN 'INTERES'              THEN sentido = 'BANCO>HUCHA'
        WHEN 'BONIFICACION_BLOQUEO' THEN sentido = 'BANCO>HUCHA'
        WHEN 'CANJE_EUROS'          THEN sentido = 'MONEDERO>BANCO'
        WHEN 'TRANSFERENCIA'        THEN sentido = 'MONEDERO>MONEDERO'
        WHEN 'DONACION'             THEN sentido = 'HUCHA>BANCO'
        WHEN 'ADELANTO_PAGA'        THEN sentido = 'BANCO>MONEDERO'
        WHEN 'SERVICIO'             THEN sentido = 'BANCO>MONEDERO'
        WHEN 'AJUSTE_MANUAL'        THEN 'BANCO' IN (origen.tipo, destino.tipo)
        ELSE TRUE                   -- CORRECCION: se comprueba abajo
    END;
    IF NOT permitido THEN
        RAISE EXCEPTION 'Un movimiento % no puede ir de % a %', NEW.tipo, origen.tipo, destino.tipo
            USING ERRCODE = 'check_violation';
    END IF;
    -- Ahorrar y retirar solo entre cuentas del mismo titular.
    IF NEW.tipo IN ('AHORRO', 'RETIRADA_HUCHA') AND origen.titular_id <> destino.titular_id THEN
        RAISE EXCEPTION 'Solo se puede ahorrar o retirar entre cuentas propias'
            USING ERRCODE = 'check_violation';
    END IF;
    -- Solo se dona desde una hucha con causa.
    IF NEW.tipo = 'DONACION' AND origen.causa IS NULL THEN
        RAISE EXCEPTION 'Solo se puede donar desde una hucha solidaria'
            USING ERRCODE = 'check_violation';
    END IF;
    -- Una corrección deshace el original entero: misma cantidad, cuentas al revés.
    IF NEW.tipo = 'CORRECCION' THEN
        SELECT * INTO original FROM movimiento WHERE id = NEW.corrige_a_id;
        IF original.tipo = 'CORRECCION' OR original.familia_id <> NEW.familia_id
           OR NEW.cantidad <> original.cantidad
           OR NEW.cuenta_origen_id <> original.cuenta_destino_id
           OR NEW.cuenta_destino_id <> original.cuenta_origen_id THEN
            RAISE EXCEPTION 'Una corrección debe anular el movimiento % entero y al revés', NEW.corrige_a_id
                USING ERRCODE = 'check_violation';
        END IF;
    END IF;

    -- Siempre en orden de id para que dos movimientos cruzados no se bloqueen
    -- mutuamente (interbloqueo).
    UPDATE cuenta
       SET saldo = saldo + CASE WHEN id = NEW.cuenta_destino_id THEN NEW.cantidad
                                ELSE -NEW.cantidad END
     WHERE id IN (SELECT c.id FROM cuenta c
                   WHERE c.id IN (NEW.cuenta_origen_id, NEW.cuenta_destino_id)
                   ORDER BY c.id
                   FOR UPDATE);
    RETURN NEW;
END $$;

INSERT INTO logro (codigo, nombre, descripcion, concepto, area_pisa, puntos, icono) VALUES
    ('PRIMER_SERVICIO', 'Mi primer negocio', 'Cobra por primera vez un servicio que has ofrecido tú', 'Emprendimiento', 'DT', 40, 'maletin');

UPDATE mecanica SET implementada = TRUE WHERE codigo = 'SERVICIOS';
