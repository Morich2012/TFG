-- =============================================================================
-- V20 · Préstamos entre hermanos (mecánica PRESTAMOS, concepto «crédito y negociación»)
--
-- Un hijo pide prestado a un hermano: cuánto, cuántos intereses (en monedas, como mucho la
-- mitad de lo prestado) y para cuándo lo devuelve (1-60 días). El hermano acepta o no, y un
-- adulto lo aprueba: entonces el dinero pasa de un monedero a otro (PRESTAMO). En la fecha se
-- devuelve solo lo prestado más los intereses (DEVOLUCION_PRESTAMO); si no hay saldo, queda
-- VENCIDO y se vuelve a intentar cada hora hasta que lo haya. Devolver a tiempo da el logro
-- «Buen pagador». Se aprende que pedir prestado cuesta y que hay que planificar la devolución.
-- =============================================================================

ALTER TABLE movimiento
    DROP CONSTRAINT movimiento_tipo_check,
    ADD CONSTRAINT movimiento_tipo_check CHECK (tipo IN (
        'RECOMPENSA_TAREA', 'PAGA', 'COMPRA', 'DEVOLUCION_COMPRA', 'AHORRO',
        'RETIRADA_HUCHA', 'INTERES', 'BONIFICACION_BLOQUEO', 'CANJE_EUROS', 'TRANSFERENCIA',
        'AJUSTE_MANUAL', 'CORRECCION', 'RECOMPENSA_RETO', 'DONACION', 'ADELANTO_PAGA',
        'SERVICIO', 'IMPUESTO', 'GASTO_COMUN', 'PRESTAMO', 'DEVOLUCION_PRESTAMO'));

-- PRESTAMO y DEVOLUCION_PRESTAMO: de un monedero a otro (de hermanos distintos).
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
        WHEN 'PRESTAMO'             THEN sentido = 'MONEDERO>MONEDERO'
        WHEN 'DEVOLUCION_PRESTAMO'  THEN sentido = 'MONEDERO>MONEDERO'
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

CREATE TABLE prestamo (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id          BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    prestatario_id      BIGINT       NOT NULL,
    prestamista_id      BIGINT       NOT NULL,
    cantidad            BIGINT       NOT NULL CHECK (cantidad BETWEEN 1 AND 1000),
    intereses           BIGINT       NOT NULL CHECK (intereses >= 0),
    fecha_devolucion    DATE         NOT NULL,
    motivo              VARCHAR(80),
    estado              VARCHAR(12)  NOT NULL DEFAULT 'PROPUESTO'
                        CHECK (estado IN ('PROPUESTO', 'ACEPTADO', 'ACTIVO', 'VENCIDO', 'DEVUELTO', 'RECHAZADO', 'CANCELADO')),
    creado_en           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    aceptado_en         TIMESTAMPTZ,
    aprobado_por        BIGINT       REFERENCES miembro(id) ON DELETE SET NULL,
    prestado_mov_id     BIGINT       REFERENCES movimiento(id),
    devuelto_mov_id     BIGINT       REFERENCES movimiento(id),
    devuelto_en         TIMESTAMPTZ,
    CONSTRAINT prestamo_hermanos CHECK (prestatario_id <> prestamista_id),
    CONSTRAINT prestamo_intereses_max CHECK (intereses * 2 <= cantidad),
    CONSTRAINT prestamo_activo_con_mov CHECK (estado NOT IN ('ACTIVO', 'VENCIDO', 'DEVUELTO') OR prestado_mov_id IS NOT NULL),
    CONSTRAINT prestamo_devuelto_con_mov CHECK ((estado = 'DEVUELTO') = (devuelto_mov_id IS NOT NULL)),
    CONSTRAINT prestamo_prestatario_fk FOREIGN KEY (familia_id, prestatario_id) REFERENCES miembro(familia_id, id) ON DELETE CASCADE,
    CONSTRAINT prestamo_prestamista_fk FOREIGN KEY (familia_id, prestamista_id) REFERENCES miembro(familia_id, id) ON DELETE CASCADE
);
CREATE INDEX prestamo_familia_idx ON prestamo(familia_id, estado);

INSERT INTO logro (codigo, nombre, descripcion, concepto, area_pisa, puntos, icono) VALUES
    ('BUEN_PAGADOR', 'Buen pagador', 'Devuelve un préstamo a tiempo, con sus intereses', 'Crédito y negociación', 'RR', 30, 'apreton');

UPDATE mecanica SET implementada = TRUE WHERE codigo = 'PRESTAMOS';
