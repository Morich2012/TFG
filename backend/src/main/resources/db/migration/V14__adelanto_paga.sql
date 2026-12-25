-- =============================================================================
-- V14 · Adelanto de paga (mecánica ADELANTO_PAGA, concepto «deuda»)
--
-- El hijo pide parte de su próxima paga ahora: como mucho la mitad, y solo uno a
-- la vez. Un adulto lo aprueba (movimiento ADELANTO_PAGA del banco al monedero) o
-- lo rechaza. La siguiente paga llega con lo adelantado más un 10 % de comisión
-- descontado (redondeado hacia arriba: al menos 1 moneda). Así ve lo que cuesta
-- pedir prestado: recibe 10 ahora y el lunes le quitan 11.
--   * El descuento se hace al pagar (ServicioPagas): la paga entra ya rebajada y
--     su concepto lo dice; la fila del adelanto apunta a esa liquidación.
--   * No hay logro: pedir prestado no se premia.
-- =============================================================================

ALTER TABLE movimiento
    DROP CONSTRAINT movimiento_tipo_check,
    ADD CONSTRAINT movimiento_tipo_check CHECK (tipo IN (
        'RECOMPENSA_TAREA', 'PAGA', 'COMPRA', 'DEVOLUCION_COMPRA',
        'AHORRO', 'RETIRADA_HUCHA', 'INTERES', 'BONIFICACION_BLOQUEO',
        'CANJE_EUROS', 'TRANSFERENCIA', 'AJUSTE_MANUAL', 'CORRECCION', 'RECOMPENSA_RETO',
        'DONACION', 'ADELANTO_PAGA'));

CREATE TABLE adelanto_paga (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id      BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    hijo_id         BIGINT       NOT NULL,
    cantidad        BIGINT       NOT NULL CHECK (cantidad > 0),
    comision        BIGINT       NOT NULL CHECK (comision >= 0),
    estado          VARCHAR(10)  NOT NULL DEFAULT 'PEDIDO'
                                 CHECK (estado IN ('PEDIDO', 'APROBADO', 'RECHAZADO', 'DEVUELTO')),
    creado_en       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    resuelto_por    BIGINT       REFERENCES miembro(id) DEFERRABLE INITIALLY DEFERRED,
    resuelto_en     TIMESTAMPTZ,
    movimiento_id   BIGINT       UNIQUE REFERENCES movimiento(id),
    liquidacion_id  BIGINT       REFERENCES liquidacion(id),
    devuelto_en     TIMESTAMPTZ,
    CONSTRAINT adelanto_resuelto CHECK ((estado = 'PEDIDO') = (resuelto_en IS NULL)),
    CONSTRAINT adelanto_pagado CHECK ((estado IN ('APROBADO', 'DEVUELTO')) = (movimiento_id IS NOT NULL)),
    CONSTRAINT adelanto_devuelto CHECK ((estado = 'DEVUELTO') = (liquidacion_id IS NOT NULL)
                                       AND (estado = 'DEVUELTO') = (devuelto_en IS NOT NULL)),
    CONSTRAINT adelanto_hijo_fk FOREIGN KEY (familia_id, hijo_id) REFERENCES miembro(familia_id, id) ON DELETE CASCADE
);
-- Uno abierto (pedido o sin devolver) por hijo.
CREATE UNIQUE INDEX adelanto_uno_abierto_idx ON adelanto_paga(hijo_id) WHERE estado IN ('PEDIDO', 'APROBADO');
CREATE INDEX adelanto_familia_idx ON adelanto_paga(familia_id);

-- Sentido de ADELANTO_PAGA: del banco al monedero, como la paga.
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

UPDATE mecanica SET implementada = TRUE WHERE codigo = 'ADELANTO_PAGA';
