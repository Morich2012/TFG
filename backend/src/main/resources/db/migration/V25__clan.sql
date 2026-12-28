-- =============================================================================
-- V25 · El Clan (RF-46 a RF-48): muro de la familia y megahucha común
--
-- Muro: cada miembro escribe mensajes de hasta 140 caracteres (o elige una frase hecha), los
-- demás reaccionan con uno de cuatro emojis fijos, y un adulto puede borrar cualquier mensaje
-- (el autor, los suyos). Al conseguir un logro sale solo un aviso en el muro (disparador sobre
-- logro_miembro), para que la familia lo celebre. Todo se borra a los 90 días, con la baja del
-- miembro y con la familia: es texto libre de menores y no hace falta guardarlo más.
--
-- Megahucha: una meta común (p. ej. «Excursión al parque de atracciones») con una cuenta nueva
-- de tipo MEGAHUCHA, de la familia y sin titular. Cada hijo aporta desde su monedero
-- (APORTACION_COMUN, monedero → megahucha) y todos ven cuánto ha puesto cada uno y lo que falta.
-- Al llenarse, todos los que aportaron ganan el logro «En equipo»; un adulto la usa
-- (USO_COMUN, megahucha → banco: lo que se compre se paga fuera de la app) y se puede empezar otra.
-- Se aprende a cooperar: entre todos se llega antes a una meta que nadie alcanzaría solo.
-- =============================================================================

ALTER TABLE cuenta
    DROP CONSTRAINT cuenta_tipo_check,
    ADD CONSTRAINT cuenta_tipo_check CHECK (tipo IN ('BANCO', 'MONEDERO', 'HUCHA', 'BOTE', 'MEGAHUCHA')),
    DROP CONSTRAINT banco_sin_titular,
    ADD CONSTRAINT banco_sin_titular CHECK ((tipo IN ('BANCO', 'BOTE', 'MEGAHUCHA')) = (titular_id IS NULL));
CREATE UNIQUE INDEX cuenta_una_megahucha_idx ON cuenta(familia_id) WHERE tipo = 'MEGAHUCHA' AND cerrada_en IS NULL;

CREATE TABLE megahucha (
    familia_id      BIGINT       PRIMARY KEY REFERENCES familia(id) ON DELETE CASCADE,
    cuenta_id       BIGINT       NOT NULL UNIQUE REFERENCES cuenta(id),
    nombre          VARCHAR(60)  NOT NULL,
    meta            BIGINT       NOT NULL CHECK (meta BETWEEN 1 AND 100000),
    creada_por      BIGINT       REFERENCES miembro(id) ON DELETE SET NULL,
    creada_en       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    llena_en        TIMESTAMPTZ
);

ALTER TABLE movimiento
    DROP CONSTRAINT movimiento_tipo_check,
    ADD CONSTRAINT movimiento_tipo_check CHECK (tipo IN (
        'RECOMPENSA_TAREA', 'PAGA', 'COMPRA', 'DEVOLUCION_COMPRA', 'AHORRO',
        'RETIRADA_HUCHA', 'INTERES', 'BONIFICACION_BLOQUEO', 'CANJE_EUROS', 'TRANSFERENCIA',
        'AJUSTE_MANUAL', 'CORRECCION', 'RECOMPENSA_RETO', 'DONACION', 'ADELANTO_PAGA',
        'SERVICIO', 'IMPUESTO', 'GASTO_COMUN', 'PRESTAMO', 'DEVOLUCION_PRESTAMO',
        'APORTACION_COMUN', 'USO_COMUN'));

-- APORTACION_COMUN: del monedero de un hijo a la megahucha. USO_COMUN: de la megahucha al banco.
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
        WHEN 'APORTACION_COMUN'     THEN sentido = 'MONEDERO>MEGAHUCHA'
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

-- El muro: mensajes de los miembros y avisos automáticos (logros, megahucha).
CREATE TABLE mensaje_muro (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id      BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    autor_id        BIGINT       NOT NULL,
    tipo            VARCHAR(16)  NOT NULL CHECK (tipo IN ('MENSAJE', 'LOGRO', 'APORTACION', 'MEGAHUCHA_LLENA')),
    texto           VARCHAR(140),
    logro_codigo    VARCHAR(40)  REFERENCES logro(codigo),
    cantidad        BIGINT       CHECK (cantidad > 0),
    creado_en       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT mensaje_muro_autor_fk FOREIGN KEY (familia_id, autor_id) REFERENCES miembro(familia_id, id) ON DELETE CASCADE,
    CONSTRAINT mensaje_muro_con_texto CHECK (tipo <> 'MENSAJE' OR length(btrim(texto)) BETWEEN 1 AND 140),
    CONSTRAINT mensaje_muro_logro CHECK ((tipo = 'LOGRO') = (logro_codigo IS NOT NULL))
);
CREATE INDEX mensaje_muro_familia_idx ON mensaje_muro(familia_id, creado_en DESC);

CREATE TABLE reaccion_muro (
    mensaje_id      BIGINT       NOT NULL REFERENCES mensaje_muro(id) ON DELETE CASCADE,
    miembro_id      BIGINT       NOT NULL REFERENCES miembro(id) ON DELETE CASCADE,
    emoji           VARCHAR(10)  NOT NULL CHECK (emoji IN ('APLAUSO', 'CORAZON', 'RISA', 'FUERZA')),
    creada_en       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    PRIMARY KEY (mensaje_id, miembro_id)
);

-- Cada logro conseguido sale solo en el muro de su familia.
CREATE FUNCTION muro_aviso_logro() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO mensaje_muro (familia_id, autor_id, tipo, logro_codigo, creado_en)
    SELECT m.familia_id, m.id, 'LOGRO', NEW.logro_codigo, NEW.conseguido_en
      FROM miembro m WHERE m.id = NEW.miembro_id AND m.dado_de_baja_en IS NULL;
    RETURN NEW;
END $$;
CREATE TRIGGER logro_miembro_muro AFTER INSERT ON logro_miembro
    FOR EACH ROW EXECUTE FUNCTION muro_aviso_logro();

INSERT INTO logro (codigo, nombre, descripcion, concepto, area_pisa, puntos, icono) VALUES
    ('EN_EQUIPO', 'En equipo', 'Aporta a la megahucha de la familia hasta llenarla entre todos', 'Cooperación y metas comunes', 'PF', 30, 'apreton');
