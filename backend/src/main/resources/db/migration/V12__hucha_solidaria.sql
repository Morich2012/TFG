-- =============================================================================
-- V12 · Hucha solidaria (mecánica HUCHA_SOLIDARIA, concepto «donación»)
--
-- Una hucha con causa (p. ej. «Comedor social») ahorra para donar. Al donar, las
-- monedas salen de la hucha al banco de la familia (movimiento DONACION) y queda
-- una donación pendiente: un adulto entrega los euros a la causa fuera de la app y
-- la marca como entregada. Al entregarla puede poner lo mismo que el hijo
-- («la familia duplica», como las empresas que igualan lo que dona su plantilla).
-- No es un pago_pendiente: ahí el adulto le debe dinero al hijo, y aquí no.
-- =============================================================================

ALTER TABLE cuenta
    ADD COLUMN causa VARCHAR(80) CHECK (causa IS NULL OR length(btrim(causa)) > 0);

ALTER TABLE cuenta
    DROP CONSTRAINT campos_de_hucha,
    ADD CONSTRAINT campos_de_hucha CHECK (tipo = 'HUCHA' OR
        (meta IS NULL AND fecha_objetivo IS NULL AND bloqueada_hasta IS NULL
         AND bonificacion_bloqueo_pb IS NULL AND bonificacion_prometida IS NULL AND causa IS NULL));

ALTER TABLE movimiento
    DROP CONSTRAINT movimiento_tipo_check,
    ADD CONSTRAINT movimiento_tipo_check CHECK (tipo IN (
        'RECOMPENSA_TAREA', 'PAGA', 'COMPRA', 'DEVOLUCION_COMPRA',
        'AHORRO', 'RETIRADA_HUCHA', 'INTERES', 'BONIFICACION_BLOQUEO',
        'CANJE_EUROS', 'TRANSFERENCIA', 'AJUSTE_MANUAL', 'CORRECCION', 'RECOMPENSA_RETO',
        'DONACION'));

CREATE TABLE donacion (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id              BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    hijo_id                 BIGINT       NOT NULL,
    hucha_id                BIGINT       NOT NULL REFERENCES cuenta(id),
    causa                   VARCHAR(80)  NOT NULL,       -- copia: la hucha se puede renombrar o cerrar
    cantidad                BIGINT       NOT NULL CHECK (cantidad > 0),             -- monedas
    importe_centimos        BIGINT       NOT NULL CHECK (importe_centimos > 0),     -- lo que dona el hijo
    aportacion_familia_centimos BIGINT   CHECK (aportacion_familia_centimos >= 0),  -- lo que pone la familia
    movimiento_id           BIGINT       NOT NULL UNIQUE REFERENCES movimiento(id),
    estado                  VARCHAR(10)  NOT NULL DEFAULT 'PENDIENTE' CHECK (estado IN ('PENDIENTE', 'ENTREGADA')),
    creada_en               TIMESTAMPTZ  NOT NULL DEFAULT now(),
    entregada_por           BIGINT       REFERENCES miembro(id) DEFERRABLE INITIALLY DEFERRED,
    entregada_en            TIMESTAMPTZ,
    CONSTRAINT donacion_entrega_completa CHECK (
        (estado = 'ENTREGADA') = (entregada_en IS NOT NULL)
        AND (estado = 'ENTREGADA') = (aportacion_familia_centimos IS NOT NULL)),
    CONSTRAINT donacion_hijo_fk FOREIGN KEY (familia_id, hijo_id) REFERENCES miembro(familia_id, id)
);
CREATE INDEX donacion_familia_idx ON donacion(familia_id) WHERE estado = 'PENDIENTE';
CREATE INDEX donacion_hijo_idx ON donacion(hijo_id);

-- Sentido de DONACION: de la hucha al banco (el dinero sale de la familia hacia la causa).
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

UPDATE mecanica SET implementada = TRUE WHERE codigo = 'HUCHA_SOLIDARIA';

INSERT INTO logro (codigo, nombre, descripcion, concepto, area_pisa, puntos, icono) VALUES
    ('PRIMERA_DONACION', 'Corazón solidario', 'Dona lo que has ahorrado en una hucha solidaria', 'Donación', 'PF', 30, 'corazon');
