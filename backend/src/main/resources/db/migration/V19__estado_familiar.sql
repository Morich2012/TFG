-- =============================================================================
-- V19 · El Estado familiar (mecánica ESTADO_FAMILIAR, concepto «impuestos y bienes comunes»)
--
-- Un adulto fija un porcentaje (0-50 %) que se retiene de cada tarea pagada a los hijos con la
-- mecánica y una meta para el bote común (p. ej. «Cena de pizza»). Lo retenido va a una cuenta
-- nueva de tipo BOTE, de la familia y sin titular (movimiento IMPUESTO, monedero → bote). Todos
-- ven quién ha aportado cuánto; el adulto decide cuándo se gasta (GASTO_COMUN, bote → banco),
-- y entonces cada hijo que aportó recibe el logro «Lo que es de todos». Se aprende que los
-- impuestos pagan cosas que se disfrutan juntos y que alguien decide en qué se gastan.
-- =============================================================================

ALTER TABLE cuenta
    DROP CONSTRAINT cuenta_tipo_check,
    ADD CONSTRAINT cuenta_tipo_check CHECK (tipo IN ('BANCO', 'MONEDERO', 'HUCHA', 'BOTE')),
    DROP CONSTRAINT banco_sin_titular,
    ADD CONSTRAINT banco_sin_titular CHECK ((tipo IN ('BANCO', 'BOTE')) = (titular_id IS NULL));
CREATE UNIQUE INDEX cuenta_un_bote_idx ON cuenta(familia_id) WHERE tipo = 'BOTE';

CREATE TABLE bote_comun (
    familia_id      BIGINT       PRIMARY KEY REFERENCES familia(id) ON DELETE CASCADE,
    cuenta_id       BIGINT       NOT NULL UNIQUE REFERENCES cuenta(id),
    nombre          VARCHAR(60)  NOT NULL,
    porcentaje      INTEGER      NOT NULL CHECK (porcentaje BETWEEN 0 AND 50),
    meta            BIGINT       CHECK (meta > 0),
    actualizado_en  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

ALTER TABLE movimiento
    DROP CONSTRAINT movimiento_tipo_check,
    ADD CONSTRAINT movimiento_tipo_check CHECK (tipo IN (
        'RECOMPENSA_TAREA', 'PAGA', 'COMPRA', 'DEVOLUCION_COMPRA', 'AHORRO',
        'RETIRADA_HUCHA', 'INTERES', 'BONIFICACION_BLOQUEO', 'CANJE_EUROS', 'TRANSFERENCIA',
        'AJUSTE_MANUAL', 'CORRECCION', 'RECOMPENSA_RETO', 'DONACION', 'ADELANTO_PAGA',
        'SERVICIO', 'IMPUESTO', 'GASTO_COMUN'));

-- IMPUESTO: del monedero del hijo al bote. GASTO_COMUN: del bote al banco de la familia.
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
        WHEN 'IMPUESTO'             THEN sentido = 'MONEDERO>BOTE'
        WHEN 'GASTO_COMUN'          THEN sentido = 'BOTE>BANCO'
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
    ('BIEN_COMUN', 'Lo que es de todos', 'La familia gasta el bote común al que has aportado', 'Impuestos y bienes comunes', 'PF', 30, 'casa');

UPDATE mecanica SET implementada = TRUE WHERE codigo = 'ESTADO_FAMILIAR';
