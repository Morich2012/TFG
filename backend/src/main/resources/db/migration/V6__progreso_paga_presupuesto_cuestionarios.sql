-- =============================================================================
-- V6 · Iteración 4: paga e inflación (RF-11, RF-17), hucha bloqueada (RF-20),
-- presupuesto (RF-21), experiencia, niveles y logros (RF-22, RF-23), retos
-- semanales (RF-24), cuestionarios (RF-44) y mecánicas por etapa (RF-25, RF-34).
--
-- Las tablas son las de las secciones 4 y 6 a 9 de docs/diseno/esquema.sql, con
-- estos cambios respecto a ese diseño (el esquema ya está actualizado):
--   * regla_paga y regla_inflacion llevan activa_desde, como regla_interes (V4),
--     para no pagar ni subir precios por periodos anteriores a la regla.
--   * evento_experiencia lleva familia_id, como toda tabla con datos de una
--     familia; así borrar_familia() puede borrar su libro y solo el suyo.
--   * Tabla nueva reto (RF-24 no tenía diseño) y tipo de movimiento
--     RECOMPENSA_RETO.
--   * familia.bloqueo_pb_semanal: premio por semana de una hucha bloqueada.
--   * recompensa.precio_exacto: precio con decimales para la inflación.
-- Las preguntas de los cuestionarios llegan en otra migración, cuando estén
-- revisadas; aquí solo van las tablas.
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Paga periódica (RF-11) e inflación de la tienda (RF-17)
-- -----------------------------------------------------------------------------

CREATE TABLE regla_paga (
    hijo_id                 BIGINT       PRIMARY KEY,
    familia_id              BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    cantidad                BIGINT       NOT NULL CHECK (cantidad > 0),
    periodicidad            periodicidad NOT NULL,
    -- SEMANAL: 1 (lunes) a 7 (domingo). MENSUAL: 1 a 28.
    dia                     SMALLINT     NOT NULL CHECK (dia BETWEEN 1 AND 28),
    -- Parte de la paga que va directa a una hucha (RF-11).
    porcentaje_ahorro       SMALLINT     NOT NULL DEFAULT 0 CHECK (porcentaje_ahorro BETWEEN 0 AND 100),
    hucha_destino_id        BIGINT       REFERENCES cuenta(id),
    activa                  BOOLEAN      NOT NULL DEFAULT TRUE,
    -- Solo se pagan los días de paga posteriores (se recuperan los atrasados).
    activa_desde            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ahorro_con_hucha CHECK (porcentaje_ahorro = 0 OR hucha_destino_id IS NOT NULL),
    CONSTRAINT dia_semanal CHECK (periodicidad = 'MENSUAL' OR dia BETWEEN 1 AND 7),
    CONSTRAINT regla_paga_hijo_fk FOREIGN KEY (familia_id, hijo_id)
        REFERENCES miembro(familia_id, id) ON DELETE CASCADE
);
CREATE INDEX regla_paga_familia_idx ON regla_paga(familia_id);
CREATE INDEX regla_paga_hucha_idx ON regla_paga(hucha_destino_id);

-- Porcentaje mensual en puntos básicos (150 = 1,5 % al mes).
CREATE TABLE regla_inflacion (
    familia_id              BIGINT       PRIMARY KEY REFERENCES familia(id) ON DELETE CASCADE,
    tipo_mensual_pb         INTEGER      NOT NULL CHECK (tipo_mensual_pb BETWEEN 1 AND 2000),
    activa                  BOOLEAN      NOT NULL DEFAULT TRUE,
    activa_desde            TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Precio teórico con decimales. La inflación lo sube cada mes y el precio que se
-- cobra (recompensa.precio) es su redondeo; así una subida del 1 % sobre 10
-- monedas no se pierde aunque cada mes, por separado, no llegue a una moneda.
-- NULL = igual al precio (nunca ha habido inflación o el adulto lo ha editado).
ALTER TABLE recompensa
    ADD COLUMN precio_exacto NUMERIC(16, 4) CHECK (precio_exacto > 0);

-- Hucha bloqueada (RF-20): premio por cada semana completa de bloqueo, en
-- puntos básicos sobre el saldo (50 = 0,5 % por semana). 0 = sin premio.
ALTER TABLE familia
    ADD COLUMN bloqueo_pb_semanal INTEGER NOT NULL DEFAULT 0 CHECK (bloqueo_pb_semanal BETWEEN 0 AND 1000);

-- Las liquidaciones periódicas nuevas: subir precios y cerrar retos.
ALTER TABLE liquidacion
    DROP CONSTRAINT liquidacion_tipo_check,
    ADD CONSTRAINT liquidacion_tipo_check CHECK (tipo IN (
        'PAGA', 'INTERES', 'CIERRE_PRESUPUESTO', 'DESBLOQUEO_HUCHA', 'INFLACION', 'RETO'));

-- -----------------------------------------------------------------------------
-- 2. Presupuesto semanal (RF-21)
-- -----------------------------------------------------------------------------

CREATE TABLE presupuesto (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id              BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    hijo_id                 BIGINT       NOT NULL,
    semana                  DATE         NOT NULL,   -- lunes de la semana
    cumplido                BOOLEAN,                 -- se rellena al cerrar la semana
    CONSTRAINT presupuesto_semana_uq UNIQUE (hijo_id, semana),
    CONSTRAINT semana_en_lunes CHECK (extract(isodow FROM semana) = 1),
    CONSTRAINT presupuesto_hijo_fk FOREIGN KEY (familia_id, hijo_id)
        REFERENCES miembro(familia_id, id) ON DELETE CASCADE
);
CREATE INDEX presupuesto_familia_idx ON presupuesto(familia_id);

CREATE TABLE partida_presupuesto (
    presupuesto_id          BIGINT       NOT NULL REFERENCES presupuesto(id) ON DELETE CASCADE,
    categoria_id            BIGINT       NOT NULL REFERENCES categoria(id),
    limite                  BIGINT       NOT NULL CHECK (limite >= 0),
    -- Para no repetir el aviso del 80 % y del 100 % (RF-21, RF-28).
    aviso_80_en             TIMESTAMPTZ,
    aviso_100_en            TIMESTAMPTZ,
    PRIMARY KEY (presupuesto_id, categoria_id)
);
CREATE INDEX partida_presupuesto_categoria_idx ON partida_presupuesto(categoria_id);

-- -----------------------------------------------------------------------------
-- 3. Experiencia, niveles y logros (RF-22, RF-23)
-- -----------------------------------------------------------------------------

-- Libro de experiencia, también de solo inserción: explica por qué se tiene
-- cada punto y permite recalcular el nivel si cambian las reglas.
CREATE TABLE evento_experiencia (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id              BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    miembro_id              BIGINT       NOT NULL,
    puntos                  INTEGER      NOT NULL CHECK (puntos > 0),
    motivo                  VARCHAR(40)  NOT NULL,  -- 'TAREA_APROBADA', 'META_CUMPLIDA', 'LOGRO'...
    origen_tipo             VARCHAR(30),
    origen_id               BIGINT,
    creado_en               TIMESTAMPTZ  NOT NULL DEFAULT now(),
    -- No dar dos veces la misma XP, tampoco si no tiene origen (NULL).
    CONSTRAINT evento_experiencia_uq UNIQUE NULLS NOT DISTINCT (miembro_id, motivo, origen_tipo, origen_id),
    CONSTRAINT evento_experiencia_miembro_fk FOREIGN KEY (familia_id, miembro_id)
        REFERENCES miembro(familia_id, id) ON DELETE CASCADE
);
CREATE INDEX evento_experiencia_miembro_idx ON evento_experiencia(miembro_id, creado_en DESC);

-- Igual que el libro contable: solo se borra dentro de borrar_familia(), y solo
-- lo de la familia marcada.
CREATE FUNCTION evento_experiencia_inmutable() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'DELETE'
       AND current_setting('tfg.borrando_familia', true) = OLD.familia_id::text THEN
        RETURN OLD;
    END IF;
    RAISE EXCEPTION 'La experiencia ganada no se puede modificar ni borrar'
        USING ERRCODE = 'integrity_constraint_violation';
END $$;

CREATE TRIGGER evento_experiencia_sin_cambios
    BEFORE UPDATE OR DELETE ON evento_experiencia
    FOR EACH ROW EXECUTE FUNCTION evento_experiencia_inmutable();

-- miembro.experiencia es una caché del libro de experiencia, como el saldo:
-- la mantiene este disparador. El nivel lo calcula el backend.
CREATE FUNCTION evento_experiencia_sumar() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    UPDATE miembro SET experiencia = experiencia + NEW.puntos WHERE id = NEW.miembro_id;
    RETURN NEW;
END $$;

CREATE TRIGGER evento_experiencia_suma
    AFTER INSERT ON evento_experiencia
    FOR EACH ROW EXECUTE FUNCTION evento_experiencia_sumar();

CREATE TABLE logro (
    codigo                  VARCHAR(40)  PRIMARY KEY,     -- 'PRIMERA_META', 'CUATRO_SEMANAS_PRESUPUESTO'
    nombre                  VARCHAR(80)  NOT NULL,
    descripcion             VARCHAR(200) NOT NULL,
    concepto                VARCHAR(80)  NOT NULL,        -- concepto financiero que premia
    area_pisa               area_pisa    NOT NULL,
    puntos                  INTEGER      NOT NULL DEFAULT 0 CHECK (puntos >= 0),
    icono                   VARCHAR(40)  NOT NULL DEFAULT 'logro',
    para_adultos            BOOLEAN      NOT NULL DEFAULT FALSE
);

CREATE TABLE logro_miembro (
    miembro_id              BIGINT       NOT NULL REFERENCES miembro(id) ON DELETE CASCADE,
    logro_codigo            VARCHAR(40)  NOT NULL REFERENCES logro(codigo),
    conseguido_en           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    PRIMARY KEY (miembro_id, logro_codigo)
);
CREATE INDEX logro_miembro_logro_idx ON logro_miembro(logro_codigo);

-- -----------------------------------------------------------------------------
-- 4. Retos semanales (RF-24)
-- -----------------------------------------------------------------------------

-- Un adulto propone un reto para una semana, el hijo lo acepta y al cerrar la
-- semana el sistema comprueba con el libro contable si lo ha superado. Superarlo
-- da experiencia y las monedas que fijó el adulto (movimiento RECOMPENSA_RETO).
CREATE TABLE reto (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id              BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    hijo_id                 BIGINT       NOT NULL,
    tipo                    VARCHAR(30)  NOT NULL CHECK (tipo IN (
                                'AHORRAR_CANTIDAD',        -- meter al menos objetivo monedas en huchas
                                'COMPLETAR_TAREAS',        -- al menos objetivo tareas aprobadas
                                'CUMPLIR_PRESUPUESTO',     -- ninguna partida superada
                                'NO_GASTAR_EN_CATEGORIA',  -- ninguna compra de categoria_id
                                'TASA_AHORRO',             -- ahorrar al menos el objetivo % de lo ganado
                                'NO_TOCAR_HUCHA',          -- ninguna retirada de huchas
                                'SALDO_MINIMO',            -- el monedero nunca baja de objetivo
                                'GASTAR_MENOS')),          -- gastar menos que la semana anterior
    objetivo                BIGINT       CHECK (objetivo > 0),
    categoria_id            BIGINT       REFERENCES categoria(id),
    semana                  DATE         NOT NULL,   -- lunes de la semana del reto
    recompensa              BIGINT       NOT NULL CHECK (recompensa > 0),   -- monedas
    puntos                  INTEGER      NOT NULL DEFAULT 0 CHECK (puntos >= 0),  -- experiencia
    estado                  VARCHAR(12)  NOT NULL DEFAULT 'PROPUESTO' CHECK (estado IN (
                                'PROPUESTO', 'ACEPTADO', 'RETIRADO', 'CADUCADO', 'SUPERADO', 'FALLADO')),
    propuesto_por           BIGINT       NOT NULL REFERENCES miembro(id) DEFERRABLE INITIALLY DEFERRED,
    propuesto_en            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    aceptado_en             TIMESTAMPTZ,
    resuelto_en             TIMESTAMPTZ,
    movimiento_id           BIGINT       UNIQUE REFERENCES movimiento(id),
    version                 INTEGER      NOT NULL DEFAULT 0,   -- bloqueo optimista
    CONSTRAINT reto_semana_en_lunes CHECK (extract(isodow FROM semana) = 1),
    CONSTRAINT reto_con_objetivo CHECK (
        (tipo IN ('AHORRAR_CANTIDAD', 'COMPLETAR_TAREAS', 'TASA_AHORRO', 'SALDO_MINIMO')) = (objetivo IS NOT NULL)),
    CONSTRAINT reto_tasa_en_porcentaje CHECK (tipo <> 'TASA_AHORRO' OR objetivo <= 100),
    -- GASTAR_MENOS: en una categoría o, sin ella, en total.
    CONSTRAINT reto_con_categoria CHECK (CASE tipo
        WHEN 'NO_GASTAR_EN_CATEGORIA' THEN categoria_id IS NOT NULL
        WHEN 'GASTAR_MENOS'           THEN TRUE
        ELSE categoria_id IS NULL END),
    CONSTRAINT reto_superado_pagado CHECK ((estado = 'SUPERADO') = (movimiento_id IS NOT NULL)),
    CONSTRAINT reto_hijo_fk FOREIGN KEY (familia_id, hijo_id)
        REFERENCES miembro(familia_id, id) ON DELETE CASCADE
);
CREATE INDEX reto_hijo_idx ON reto(hijo_id, semana DESC);
CREATE INDEX reto_familia_idx ON reto(familia_id);
CREATE INDEX reto_categoria_idx ON reto(categoria_id);

ALTER TABLE movimiento
    DROP CONSTRAINT movimiento_tipo_check,
    ADD CONSTRAINT movimiento_tipo_check CHECK (tipo IN (
        'RECOMPENSA_TAREA', 'PAGA', 'COMPRA', 'DEVOLUCION_COMPRA',
        'AHORRO', 'RETIRADA_HUCHA', 'INTERES', 'BONIFICACION_BLOQUEO',
        'CANJE_EUROS', 'TRANSFERENCIA', 'AJUSTE_MANUAL', 'CORRECCION', 'RECOMPENSA_RETO'));

-- Igual que en V2, con el sentido de RECOMPENSA_RETO (del banco al monedero).
-- Sin esta línea el CASE lo dejaría pasar en cualquier sentido.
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

-- -----------------------------------------------------------------------------
-- 5. Cuestionario de conocimientos antes y después (RF-44, evaluación)
-- -----------------------------------------------------------------------------

CREATE TABLE cuestionario (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codigo                  VARCHAR(40)  NOT NULL UNIQUE,  -- 'CONOCIMIENTOS_8_12', 'CONOCIMIENTOS_ADULTOS'
    titulo                  VARCHAR(80)  NOT NULL,
    destinatario            VARCHAR(10)  NOT NULL CHECK (destinatario IN ('HIJO', 'ADULTO'))
);

CREATE TABLE pregunta (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    cuestionario_id         BIGINT       NOT NULL REFERENCES cuestionario(id) ON DELETE CASCADE,
    orden                   SMALLINT     NOT NULL,
    enunciado               VARCHAR(400) NOT NULL,
    area_pisa               area_pisa    NOT NULL,
    opciones                JSONB        NOT NULL,   -- ["opción A", "opción B", ...]
    opcion_correcta         SMALLINT     NOT NULL,   -- posición en opciones, desde 0
    CONSTRAINT pregunta_orden_uq UNIQUE (cuestionario_id, orden),
    CONSTRAINT opciones_en_lista CHECK (jsonb_typeof(opciones) = 'array' AND jsonb_array_length(opciones) >= 2),
    CONSTRAINT opcion_correcta_existe CHECK (opcion_correcta BETWEEN 0 AND jsonb_array_length(opciones) - 1)
);

CREATE TABLE intento_cuestionario (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    cuestionario_id         BIGINT       NOT NULL REFERENCES cuestionario(id),
    miembro_id              BIGINT       NOT NULL REFERENCES miembro(id) ON DELETE CASCADE,
    momento                 VARCHAR(10)  NOT NULL CHECK (momento IN ('INICIAL', 'FINAL')),
    aciertos                SMALLINT     NOT NULL CHECK (aciertos >= 0),
    total                   SMALLINT     NOT NULL CHECK (total > 0),
    respondido_en           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT intento_momento_uq UNIQUE (cuestionario_id, miembro_id, momento),
    CONSTRAINT intento_aciertos_max CHECK (aciertos <= total)
);
CREATE INDEX intento_cuestionario_miembro_idx ON intento_cuestionario(miembro_id);

CREATE TABLE respuesta_cuestionario (
    intento_id              BIGINT       NOT NULL REFERENCES intento_cuestionario(id) ON DELETE CASCADE,
    pregunta_id             BIGINT       NOT NULL REFERENCES pregunta(id),
    opcion_elegida          SMALLINT     NOT NULL,
    PRIMARY KEY (intento_id, pregunta_id)
);
CREATE INDEX respuesta_cuestionario_pregunta_idx ON respuesta_cuestionario(pregunta_id);

-- -----------------------------------------------------------------------------
-- 6. Datos iniciales
-- -----------------------------------------------------------------------------

-- Catálogo de logros de docs/diseno/esquema.sql, más PRIMER_RETO (RF-24). Cada
-- uno premia un comportamiento financiero concreto, no la actividad en la app.
INSERT INTO logro (codigo, nombre, descripcion, concepto, area_pisa, puntos, icono) VALUES
    ('PRIMERA_TAREA',          'Primer sueldo',          'Cobra tu primera tarea',                           'Ingreso por trabajo',    'DT', 10, 'moneda'),
    ('PRIMERA_COMPRA',         'Primera decisión',       'Compra tu primera recompensa en la tienda',        'Coste de oportunidad',   'DT', 10, 'bolsa'),
    ('PRIMERA_HUCHA',          'Hucha estrenada',        'Crea tu primera hucha con una meta',               'Ahorro con objetivo',    'PG', 10, 'hucha'),
    ('PRIMERA_META',           'Objetivo cumplido',      'Llena una hucha hasta su meta',                    'Ahorro con objetivo',    'PG', 50, 'trofeo'),
    ('AHORRADOR_CONSTANTE',    'Ahorrador constante',    'Ahorra algo 10 semanas seguidas',                  'Hábito de ahorro',       'PG', 100,'calendario'),
    ('PRIMER_INTERES',         'Mi dinero trabaja',      'Recibe tu primer interés',                         'Interés',                'RR', 20, 'grafica'),
    ('INTERES_10',             'Diez de regalo',         'Tus huchas han generado 10 monedas de interés',    'Interés',                'RR', 50, 'grafica'),
    ('ESPERA_CUMPLIDA',        'Paciencia de oro',       'Mantén una hucha bloqueada hasta su fecha',        'Gratificación diferida', 'PG', 50, 'candado'),
    ('SEMANA_EN_PRESUPUESTO',  'Cuentas claras',         'Termina una semana dentro del presupuesto',        'Presupuesto',            'PG', 30, 'lista'),
    ('CUATRO_SEMANAS_PRESUPUESTO','Planificador',        'Cuatro semanas seguidas dentro del presupuesto',   'Presupuesto',            'PG', 100,'lista'),
    ('PRIMER_RETO',            'Reto superado',          'Supera tu primer reto semanal',                    'Planificación',          'PG', 30, 'diana');

-- Respetar lo que cada hijo ya usa. Con las reglas de etapa y nivel, un hijo de
-- nivel 1 no podría usar las huchas con meta (nivel 2) ni cobrar interés
-- (nivel 5), y quien ya las usaba las perdería al actualizar. Se dejan
-- activadas a mano, como si lo hubiera hecho el administrador de la familia.
INSERT INTO mecanica_miembro (miembro_id, mecanica_codigo, estado, cambiado_por)
SELECT DISTINCT m.id, x.codigo, 'ACTIVADA', a.id
  FROM miembro m
  JOIN miembro a ON a.familia_id = m.familia_id AND a.rol = 'ADULTO_ADMIN'
  JOIN cuenta c ON c.titular_id = m.id AND c.tipo = 'HUCHA'
  LEFT JOIN regla_interes r ON r.familia_id = m.familia_id AND r.activa
 CROSS JOIN LATERAL (VALUES
        ('HUCHA_META'),
        (CASE r.modalidad WHEN 'SIMPLE' THEN 'INTERES_SIMPLE' WHEN 'COMPUESTO' THEN 'INTERES_COMPUESTO' END),
        (CASE WHEN c.bloqueada_hasta IS NOT NULL THEN 'HUCHA_BLOQUEADA' END)) AS x(codigo)
 WHERE m.rol = 'HIJO' AND m.dado_de_baja_en IS NULL AND x.codigo IS NOT NULL;
