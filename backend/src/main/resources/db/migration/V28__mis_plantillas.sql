-- V28: «Mis plantillas» de cada familia, bellotas respaldadas en la megahucha y el bote común pasa a
-- llamarse «Caja de impuestos».
--
-- * Cada familia puede añadir sus propias plantillas de tareas y de premios (familia_id; las del
--   catálogo siguen con familia_id NULL) y cambiar el nombre y el precio de las del catálogo, u
--   ocultarlas, sin tocarlas para las demás familias: plantilla_ajuste guarda lo que cambia cada
--   familia sobre una plantilla del catálogo, con el mismo id (así la ruta de la plantilla no cambia).
-- * Una tarea o un premio creados desde una plantilla no la referencian (solo copian sus datos), así
--   que borrar o cambiar una plantilla no toca nada de lo ya creado.
-- * APORTACION_RESPALDADA: un adulto pone en la megahucha bellotas nuevas desde el banco de la
--   familia. Están respaldadas por dinero real de los padres (lo pagan cuando se use la megahucha),
--   así que no se crean bellotas de la nada.

ALTER TABLE plantilla_tarea
    ADD COLUMN familia_id BIGINT REFERENCES familia(id) ON DELETE CASCADE;
ALTER TABLE plantilla_recompensa
    ADD COLUMN familia_id BIGINT REFERENCES familia(id) ON DELETE CASCADE;
CREATE INDEX plantilla_tarea_familia_idx ON plantilla_tarea(familia_id) WHERE familia_id IS NOT NULL;
CREATE INDEX plantilla_recompensa_familia_idx ON plantilla_recompensa(familia_id) WHERE familia_id IS NOT NULL;

CREATE TABLE plantilla_ajuste (
    familia_id              BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    tipo                    VARCHAR(10)  NOT NULL CHECK (tipo IN ('TAREA', 'RECOMPENSA')),
    plantilla_id            BIGINT       NOT NULL,
    nombre                  VARCHAR(80),
    precio                  BIGINT       CHECK (precio > 0),
    precio_euros            NUMERIC(8, 2) CHECK (precio_euros > 0),
    oculta                  BOOLEAN      NOT NULL DEFAULT FALSE,
    PRIMARY KEY (familia_id, tipo, plantilla_id)
);

-- El nombre que ven las familias (el código sigue diciendo «bote»: cuenta BOTE, V19).
UPDATE cuenta SET nombre = 'Caja de impuestos' WHERE tipo = 'BOTE' AND nombre = 'Bote común';
UPDATE logro SET descripcion = 'La familia gasta la caja de impuestos a la que has aportado'
 WHERE codigo = 'BIEN_COMUN';

ALTER TABLE movimiento
    DROP CONSTRAINT movimiento_tipo_check,
    ADD CONSTRAINT movimiento_tipo_check CHECK (tipo IN (
        'RECOMPENSA_TAREA', 'PAGA', 'COMPRA', 'DEVOLUCION_COMPRA', 'AHORRO',
        'RETIRADA_HUCHA', 'INTERES', 'BONIFICACION_BLOQUEO', 'CANJE_EUROS', 'TRANSFERENCIA',
        'AJUSTE_MANUAL', 'CORRECCION', 'RECOMPENSA_RETO', 'DONACION', 'ADELANTO_PAGA',
        'SERVICIO', 'IMPUESTO', 'GASTO_COMUN', 'PRESTAMO', 'DEVOLUCION_PRESTAMO',
        'APORTACION_COMUN', 'USO_COMUN', 'RECOMPENSA_LOGRO', 'APORTACION_RESPALDADA'));

-- Igual que en V27, con APORTACION_RESPALDADA: del banco de los padres a la megahucha.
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
        WHEN 'RECOMPENSA_LOGRO'     THEN sentido = 'BANCO>MONEDERO'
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
        WHEN 'APORTACION_COMUN'     THEN sentido = 'MONEDERO>MEGAHUCHA'
        WHEN 'APORTACION_RESPALDADA' THEN sentido = 'BANCO>MEGAHUCHA'
        WHEN 'USO_COMUN'            THEN sentido = 'MEGAHUCHA>BANCO'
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
