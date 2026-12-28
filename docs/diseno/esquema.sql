-- =============================================================================
-- Esquema de la base de datos (PostgreSQL 16) · borrador de diseño T4
--
-- Cubre el núcleo y los módulos del MVP (historias Must y Should de las
-- iteraciones 1 a 5). Los módulos posteriores (préstamos, Estado familiar,
-- clan, Aprende, personalización) se añadirán con sus propias migraciones.
--
-- En el backend este fichero se divide en migraciones de Flyway
-- (V1__nucleo.sql, V2__correcciones_modelo.sql, V3__tareas.sql, ...). Aquí está
-- junto para poder revisarlo y probarlo de una vez:
--   psql -v ON_ERROR_STOP=1 -f esquema.sql
--
-- Convenciones:
--   * Cantidades de monedas: BIGINT (RNF-07). Euros: BIGINT en céntimos.
--   * Fechas y horas: TIMESTAMPTZ; los días y periodos (semana, mes) se
--     calculan en la zona horaria de la familia (familia.zona_horaria).
--   * Toda tabla con datos de una familia lleva familia_id para filtrar cada
--     consulta por la familia del token (RNF-03). Las FK a otra fila de la
--     familia son compuestas, (familia_id, x_id), para que la base de datos
--     impida mezclar familias.
--   * Nombres: singular y snake_case. FK de pertenencia: <rol>_id (hijo_id,
--     titular_id); FK de autoría: <acción>_por (creada_por, revisada_por).
--   * Las FK de autoría de las tablas nuevas son DEFERRABLE INITIALLY DEFERRED:
--     se comprueban al confirmar la transacción. Si no, borrar_familia falla
--     cuando una fila a dos niveles de familia (revision_tarea) apunta a un
--     miembro que la cascada ya ha borrado.
--   * Valores cerrados: VARCHAR con CHECK (o un dominio si se repiten), que
--     encaja con @Enumerated(STRING) y deja añadir valores con un ALTER.
--   * VARCHAR(n) donde el límite es una regla del contrato de la API.
-- =============================================================================

-- Conjuntos de valores que se repiten en varias tablas.
CREATE DOMAIN area_pisa AS VARCHAR(2)
    CHECK (VALUE IN ('DT', 'PG', 'RR', 'PF'));      -- áreas del marco de PISA
CREATE DOMAIN periodicidad AS VARCHAR(10)
    CHECK (VALUE IN ('SEMANAL', 'MENSUAL'));

-- -----------------------------------------------------------------------------
-- 1. Familias, miembros y acceso
-- -----------------------------------------------------------------------------

CREATE TABLE familia (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre                  VARCHAR(60)  NOT NULL,
    nombre_moneda           VARCHAR(30)  NOT NULL DEFAULT 'bellotas',  -- 'monedas' hasta V23
    -- Cuántas monedas equivalen a 1 euro (RF-35). Ej.: 10 -> 10 monedas = 1 €.
    monedas_por_euro        INTEGER      NOT NULL DEFAULT 10 CHECK (monedas_por_euro > 0),
    -- Zona IANA en la que empiezan el día, la semana y el mes de la familia.
    zona_horaria            VARCHAR(40)  NOT NULL DEFAULT 'Europe/Madrid',
    -- (V6) Premio por semana de una hucha bloqueada (RF-20), en pb sobre el saldo.
    bloqueo_pb_semanal      INTEGER      NOT NULL DEFAULT 100 CHECK (bloqueo_pb_semanal BETWEEN 0 AND 1000),
    creada_en               TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE miembro (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id              BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    rol                     VARCHAR(20)  NOT NULL CHECK (rol IN ('ADULTO_ADMIN', 'ADULTO', 'HIJO')),
    nombre                  VARCHAR(40)  NOT NULL,          -- nombre o apodo (RNF-05)
    avatar                  VARCHAR(40)  NOT NULL DEFAULT 'avatar-1',
    -- Solo adultos: credenciales de acceso (RF-01, RNF-01).
    email                   VARCHAR(254) UNIQUE CHECK (email = lower(email)),
    hash_contrasena         VARCHAR(100),
    -- Solo hijos: año de nacimiento, para abrir etapas por edad (RF-34).
    -- Se guarda solo el año por minimización de datos (RNF-05).
    anio_nacimiento         SMALLINT     CHECK (anio_nacimiento BETWEEN 1990 AND 2100),
    -- Solo hijos: PIN de 4-6 cifras con hash, para entrar en un dispositivo
    -- compartido o si falla la huella (RF-04).
    hash_pin                VARCHAR(100),
    -- Gamificación (RF-22). Se recalculan desde evento_experiencia.
    experiencia             INTEGER      NOT NULL DEFAULT 0 CHECK (experiencia >= 0),
    nivel                   SMALLINT     NOT NULL DEFAULT 1 CHECK (nivel >= 1),
    -- Los padres pueden fijar la etapa a mano (RF-34). NULL = automática.
    etapa_fijada            SMALLINT,                       -- FK a etapa, al final de la sección 2
    consentimiento_en       TIMESTAMPTZ,                    -- RNF-06, lo da el adulto al dar de alta
    creado_en               TIMESTAMPTZ  NOT NULL DEFAULT now(),
    dado_de_baja_en         TIMESTAMPTZ,
    CONSTRAINT adulto_con_credenciales CHECK (
        rol = 'HIJO' OR (email IS NOT NULL AND hash_contrasena IS NOT NULL)),
    CONSTRAINT hijo_sin_correo CHECK (
        rol <> 'HIJO' OR (email IS NULL AND hash_contrasena IS NULL)),
    CONSTRAINT adulto_sin_datos_de_hijo CHECK (
        rol = 'HIJO' OR (anio_nacimiento IS NULL AND hash_pin IS NULL AND etapa_fijada IS NULL)),
    -- Destino de las FK compuestas (familia_id, x_id) de otras tablas.
    CONSTRAINT miembro_familia_uq UNIQUE (familia_id, id)
);
CREATE INDEX miembro_familia_idx ON miembro(familia_id);
-- Solo un administrador por familia.
CREATE UNIQUE INDEX miembro_un_admin_idx ON miembro(familia_id) WHERE rol = 'ADULTO_ADMIN';

-- Dispositivo vinculado de un hijo (o sesión de un adulto). Guarda el hash del
-- token de refresco; el token de acceso (JWT) dura poco y no se guarda.
CREATE TABLE dispositivo (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    miembro_id              BIGINT       NOT NULL REFERENCES miembro(id) ON DELETE CASCADE,
    nombre                  VARCHAR(60)  NOT NULL,          -- "Tablet de Lucía"
    hash_token_refresco     VARCHAR(100) NOT NULL UNIQUE,
    token_push              VARCHAR(255),            -- token de Firebase Cloud Messaging (RF-28)
    creado_en               TIMESTAMPTZ  NOT NULL DEFAULT now(),
    ultimo_uso_en           TIMESTAMPTZ,
    revocado_en             TIMESTAMPTZ
);
CREATE INDEX dispositivo_miembro_idx ON dispositivo(miembro_id);

-- Códigos de un solo uso: vincular el dispositivo de un hijo con un QR (RF-04)
-- o invitar a un segundo adulto (RF-02).
CREATE TABLE codigo_acceso (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id              BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    tipo                    VARCHAR(20)  NOT NULL CHECK (tipo IN ('VINCULACION', 'INVITACION')),
    miembro_id              BIGINT,                         -- hijo a vincular
    hash_codigo             VARCHAR(100) NOT NULL UNIQUE,
    creado_por              BIGINT       NOT NULL REFERENCES miembro(id),
    expira_en               TIMESTAMPTZ  NOT NULL,
    usado_en                TIMESTAMPTZ,
    CONSTRAINT vinculacion_con_hijo CHECK ((tipo = 'VINCULACION') = (miembro_id IS NOT NULL)),
    CONSTRAINT codigo_acceso_miembro_fk FOREIGN KEY (familia_id, miembro_id)
        REFERENCES miembro(familia_id, id) ON DELETE CASCADE
);
CREATE INDEX codigo_acceso_familia_idx ON codigo_acceso(familia_id);
CREATE INDEX codigo_acceso_miembro_idx ON codigo_acceso(miembro_id);

-- -----------------------------------------------------------------------------
-- 2. Etapas, mecánicas y desbloqueos (RF-25, RF-34)
-- -----------------------------------------------------------------------------

CREATE TABLE etapa (
    numero                  SMALLINT     PRIMARY KEY CHECK (numero BETWEEN 1 AND 5),
    nombre                  VARCHAR(60)  NOT NULL,
    edad_minima             SMALLINT     NOT NULL,
    nivel_minimo            SMALLINT     NOT NULL
);

-- Catálogo de mecánicas. Lo rellena una migración, no los usuarios.
CREATE TABLE mecanica (
    codigo                  VARCHAR(40)  PRIMARY KEY,       -- 'HUCHA_META', 'INTERES_SIMPLE'...
    nombre                  VARCHAR(80)  NOT NULL,
    concepto                VARCHAR(80)  NOT NULL,          -- concepto financiero que enseña
    area_pisa               area_pisa    NOT NULL,
    etapa                   SMALLINT     NOT NULL REFERENCES etapa(numero),
    nivel_minimo            SMALLINT     NOT NULL DEFAULT 1,
    implementada            BOOLEAN      NOT NULL DEFAULT FALSE
);

-- Excepciones que fijan los padres para un hijo: adelantar o desactivar.
CREATE TABLE mecanica_miembro (
    miembro_id              BIGINT       NOT NULL REFERENCES miembro(id) ON DELETE CASCADE,
    mecanica_codigo         VARCHAR(40)  NOT NULL REFERENCES mecanica(codigo),
    estado                  VARCHAR(12)  NOT NULL CHECK (estado IN ('ACTIVADA', 'DESACTIVADA')),
    cambiado_por            BIGINT       NOT NULL REFERENCES miembro(id),
    cambiado_en             TIMESTAMPTZ  NOT NULL DEFAULT now(),
    PRIMARY KEY (miembro_id, mecanica_codigo)
);

-- La etapa fijada a mano apunta al catálogo (antes era un CHECK 1-5).
ALTER TABLE miembro ADD CONSTRAINT miembro_etapa_fijada_fk
    FOREIGN KEY (etapa_fijada) REFERENCES etapa(numero);

-- -----------------------------------------------------------------------------
-- 3. Cuentas y movimientos: el libro contable (RF-09, RF-10, RNF-07..09)
-- -----------------------------------------------------------------------------

-- Categorías de gasto (RF-16). familia_id NULL = categoría común a todas.
CREATE TABLE categoria (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codigo                  VARCHAR(20)  UNIQUE,  -- (V5) solo las comunes: DINERO_REAL, OCIO...
    familia_id              BIGINT       REFERENCES familia(id) ON DELETE CASCADE,
    nombre                  VARCHAR(40)  NOT NULL,
    icono                   VARCHAR(40)  NOT NULL DEFAULT 'categoria',
    -- NULLS NOT DISTINCT: dos categorías comunes (familia_id NULL) tampoco
    -- pueden llamarse igual.
    CONSTRAINT categoria_nombre_uq UNIQUE NULLS NOT DISTINCT (familia_id, nombre),
    CONSTRAINT codigo_solo_comunes CHECK (codigo IS NULL OR familia_id IS NULL)  -- (V5)
);

-- Cada monedero, hucha o fondo es una cuenta. La cuenta BANCO de la familia
-- emite el dinero nuevo (recompensas, paga, intereses) y recibe el gastado;
-- es la única que puede quedar en negativo: su saldo negativo es el total de
-- monedas en circulación en la familia.
CREATE TABLE cuenta (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id              BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    tipo                    VARCHAR(12)  NOT NULL CHECK (tipo IN ('BANCO', 'MONEDERO', 'HUCHA')),
    titular_id              BIGINT,
    nombre                  VARCHAR(60)  NOT NULL,
    -- Saldo cacheado. Solo lo actualiza el disparador de movimiento: el
    -- disparador cuenta_saldo_protegido rechaza cualquier otro cambio.
    saldo                   BIGINT       NOT NULL DEFAULT 0,
    -- Solo huchas (RF-18, RF-20)
    meta                    BIGINT       CHECK (meta > 0),
    fecha_objetivo          DATE,
    bloqueada_hasta         DATE,
    bonificacion_bloqueo_pb INTEGER      CHECK (bonificacion_bloqueo_pb BETWEEN 0 AND 10000),
    -- Premio fijado al bloquear (V10): lo que el hijo ve es lo que cobra.
    bonificacion_prometida  BIGINT       CHECK (bonificacion_prometida >= 0),
    icono                   VARCHAR(40),
    creada_en               TIMESTAMPTZ  NOT NULL DEFAULT now(),
    cerrada_en              TIMESTAMPTZ,
    CONSTRAINT saldo_no_negativo CHECK (tipo = 'BANCO' OR saldo >= 0),       -- RNF-08
    CONSTRAINT banco_sin_titular CHECK ((tipo = 'BANCO') = (titular_id IS NULL)),
    CONSTRAINT campos_de_hucha CHECK (tipo = 'HUCHA' OR
        (meta IS NULL AND fecha_objetivo IS NULL AND bloqueada_hasta IS NULL
         AND bonificacion_bloqueo_pb IS NULL AND bonificacion_prometida IS NULL)),
    CONSTRAINT bloqueo_completo CHECK (
        (bloqueada_hasta IS NULL) = (bonificacion_prometida IS NULL)
        AND (bloqueada_hasta IS NULL) = (bonificacion_bloqueo_pb IS NULL)),
    -- El titular es de la misma familia que la cuenta.
    CONSTRAINT cuenta_titular_fk FOREIGN KEY (familia_id, titular_id)
        REFERENCES miembro(familia_id, id) ON DELETE CASCADE,
    CONSTRAINT cuenta_familia_uq UNIQUE (familia_id, id)
);
CREATE INDEX cuenta_familia_idx ON cuenta(familia_id);
CREATE INDEX cuenta_titular_idx ON cuenta(titular_id);
CREATE UNIQUE INDEX cuenta_un_banco_idx ON cuenta(familia_id) WHERE tipo = 'BANCO';
CREATE UNIQUE INDEX cuenta_un_monedero_idx ON cuenta(titular_id) WHERE tipo = 'MONEDERO';

-- Un movimiento lleva una cantidad positiva de una cuenta a otra.
CREATE TABLE movimiento (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id              BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    cuenta_origen_id        BIGINT       NOT NULL REFERENCES cuenta(id),
    cuenta_destino_id       BIGINT       NOT NULL REFERENCES cuenta(id),
    cantidad                BIGINT       NOT NULL CHECK (cantidad > 0),
    tipo                    VARCHAR(24)  NOT NULL CHECK (tipo IN (
                                'RECOMPENSA_TAREA', 'PAGA', 'COMPRA', 'DEVOLUCION_COMPRA',
                                'AHORRO', 'RETIRADA_HUCHA', 'INTERES', 'BONIFICACION_BLOQUEO',
                                'CANJE_EUROS', 'TRANSFERENCIA', 'AJUSTE_MANUAL', 'CORRECCION',
                                'RECOMPENSA_RETO')),   -- (V6) reto semanal superado
    categoria_id            BIGINT       REFERENCES categoria(id),
    concepto                VARCHAR(140) NOT NULL,
    autor_id                BIGINT       REFERENCES miembro(id),  -- NULL = el sistema
    -- Qué operación lo originó (tarea, compra, liquidación...), para enlazar
    -- el historial con su contexto sin claves foráneas a cada módulo.
    origen_tipo             VARCHAR(30),
    origen_id               BIGINT,
    -- Una corrección anula el original entero y solo una vez (UNIQUE).
    corrige_a_id            BIGINT       UNIQUE REFERENCES movimiento(id),
    -- Evita cobrar dos veces si el móvil repite la petición (cabecera
    -- Idempotency-Key de la API).
    clave_idempotencia      VARCHAR(64),
    creado_en               TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT cuentas_distintas CHECK (cuenta_origen_id <> cuenta_destino_id),
    CONSTRAINT correccion_enlazada CHECK ((tipo = 'CORRECCION') = (corrige_a_id IS NOT NULL)),
    CONSTRAINT movimiento_idempotencia_uq UNIQUE (familia_id, clave_idempotencia)
);
CREATE INDEX movimiento_origen_idx  ON movimiento(cuenta_origen_id, creado_en DESC);
CREATE INDEX movimiento_destino_idx ON movimiento(cuenta_destino_id, creado_en DESC);
CREATE INDEX movimiento_origen_op_idx ON movimiento(origen_tipo, origen_id);
CREATE INDEX movimiento_categoria_idx ON movimiento(categoria_id);

-- RNF-09: el libro solo admite inserciones. La única excepción es borrar una
-- familia entera con borrar_familia() (derecho de supresión, RGPD art. 17),
-- que marca la transacción con el id de esa familia en tfg.borrando_familia:
-- solo se borran movimientos de la familia marcada, nunca los de otra.
CREATE FUNCTION movimiento_inmutable() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'DELETE'
       AND current_setting('tfg.borrando_familia', true) = OLD.familia_id::text THEN
        RETURN OLD;
    END IF;
    RAISE EXCEPTION 'Los movimientos no se pueden modificar ni borrar; registra una corrección'
        USING ERRCODE = 'integrity_constraint_violation';
END $$;

CREATE TRIGGER movimiento_sin_cambios
    BEFORE UPDATE OR DELETE ON movimiento
    FOR EACH ROW EXECUTE FUNCTION movimiento_inmutable();

-- Al insertar un movimiento se actualizan los dos saldos en la misma
-- transacción. El UPDATE bloquea las filas de las cuentas, así que dos compras
-- simultáneas se ejecutan una detrás de otra, y si la segunda deja el saldo en
-- negativo la restricción saldo_no_negativo la rechaza (RNF-08).
CREATE FUNCTION movimiento_aplicar_saldos() RETURNS trigger LANGUAGE plpgsql AS $$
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

CREATE TRIGGER movimiento_saldos
    AFTER INSERT ON movimiento
    FOR EACH ROW EXECUTE FUNCTION movimiento_aplicar_saldos();

-- El saldo solo cambia desde movimiento_aplicar_saldos (profundidad de
-- disparador 2). Un UPDATE directo del saldo (profundidad 1) se rechaza.
CREATE FUNCTION cuenta_saldo_protegido() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.saldo IS DISTINCT FROM OLD.saldo AND pg_trigger_depth() < 2 THEN
        RAISE EXCEPTION 'El saldo solo cambia con un movimiento'
            USING ERRCODE = 'integrity_constraint_violation';
    END IF;
    RETURN NEW;
END $$;

CREATE TRIGGER cuenta_saldo_protegido
    BEFORE UPDATE OF saldo ON cuenta
    FOR EACH ROW EXECUTE FUNCTION cuenta_saldo_protegido();

-- Supresión completa de una familia (RGPD art. 17). Es la única forma de borrar
-- movimientos: marca la transacción con el id de la familia para que
-- movimiento_inmutable permita borrar los suyos y solo los suyos.
CREATE FUNCTION borrar_familia(p_familia_id BIGINT) RETURNS VOID LANGUAGE plpgsql AS $$
BEGIN
    PERFORM set_config('tfg.borrando_familia', p_familia_id::text, true);   -- solo esta transacción
    DELETE FROM familia WHERE id = p_familia_id;
    PERFORM set_config('tfg.borrando_familia', '', true);
END $$;

-- Comprobación de cuadre: el saldo cacheado coincide con el libro.
-- Se usa en las pruebas y en una tarea programada de auditoría.
CREATE VIEW cuenta_cuadre AS
SELECT c.id, c.saldo AS saldo_cacheado,
       COALESCE((SELECT sum(cantidad) FROM movimiento WHERE cuenta_destino_id = c.id), 0)
     - COALESCE((SELECT sum(cantidad) FROM movimiento WHERE cuenta_origen_id  = c.id), 0)
       AS saldo_libro
  FROM cuenta c;

-- -----------------------------------------------------------------------------
-- 4. Reglas automáticas: paga e interés (RF-11, RF-19)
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
    -- (V6) Solo se pagan los días de paga posteriores (se recuperan los atrasados).
    activa_desde            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ahorro_con_hucha CHECK (porcentaje_ahorro = 0 OR hucha_destino_id IS NOT NULL),
    CONSTRAINT dia_semanal CHECK (periodicidad = 'MENSUAL' OR dia BETWEEN 1 AND 7),
    CONSTRAINT regla_paga_hijo_fk FOREIGN KEY (familia_id, hijo_id)
        REFERENCES miembro(familia_id, id) ON DELETE CASCADE
);
CREATE INDEX regla_paga_familia_idx ON regla_paga(familia_id);
CREATE INDEX regla_paga_hucha_idx ON regla_paga(hucha_destino_id);

-- Una regla de interés por familia. Tipo en puntos básicos por periodo
-- (200 pb = 2 % semanal). Interés = floor(base * tipo_pb / 10000).
CREATE TABLE regla_interes (
    familia_id              BIGINT       PRIMARY KEY REFERENCES familia(id) ON DELETE CASCADE,
    tipo_pb                 INTEGER      NOT NULL CHECK (tipo_pb BETWEEN 1 AND 10000),
    modalidad               VARCHAR(10)  NOT NULL CHECK (modalidad IN ('SIMPLE', 'COMPUESTO')),
    periodicidad            periodicidad NOT NULL,
    activa                  BOOLEAN      NOT NULL DEFAULT TRUE,
    -- Desde cuándo está activa (V4): solo se liquidan los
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
                                'PAGA', 'INTERES', 'CIERRE_PRESUPUESTO', 'DESBLOQUEO_HUCHA',
                                'INFLACION', 'RETO')),   -- (V6)
    referencia_id           BIGINT       NOT NULL,   -- hijo, hucha o presupuesto
    periodo                 DATE         NOT NULL,   -- inicio de la semana o del mes
    ejecutada_en            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT liquidacion_periodo_uq UNIQUE (tipo, referencia_id, periodo)
);
CREATE INDEX liquidacion_familia_idx ON liquidacion(familia_id);

-- -----------------------------------------------------------------------------
-- 5. Tareas (RF-06..08, RF-37)
-- -----------------------------------------------------------------------------

CREATE TABLE plantilla_tarea (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    titulo                  VARCHAR(80)  NOT NULL,
    grupo                   VARCHAR(30)  NOT NULL,   -- limpieza, recoger, cocina, recados, jardín
    recompensa_sugerida     BIGINT       NOT NULL CHECK (recompensa_sugerida > 0),
    icono                   VARCHAR(40)  NOT NULL DEFAULT 'tarea'
);

CREATE TABLE tarea (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id              BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    titulo                  VARCHAR(80)  NOT NULL,
    descripcion             VARCHAR(500),
    recompensa              BIGINT       NOT NULL CHECK (recompensa > 0),
    periodicidad            VARCHAR(10)  NOT NULL CHECK (periodicidad IN ('UNICA', 'DIARIA', 'SEMANAL')),
    -- Para SEMANAL: días como máscara de bits (lunes = 1, martes = 2, ... domingo = 64).
    dias_semana             SMALLINT     CHECK (dias_semana BETWEEN 1 AND 127),
    fecha_limite            DATE,                    -- para UNICA
    icono                   VARCHAR(40)  NOT NULL DEFAULT 'tarea',
    creada_por              BIGINT       NOT NULL REFERENCES miembro(id) DEFERRABLE INITIALLY DEFERRED,
    creada_en               TIMESTAMPTZ  NOT NULL DEFAULT now(),
    archivada_en            TIMESTAMPTZ,
    CONSTRAINT semanal_con_dias CHECK ((periodicidad = 'SEMANAL') = (dias_semana IS NOT NULL)),
    CONSTRAINT tarea_familia_uq UNIQUE (familia_id, id)
);

CREATE TABLE tarea_hijo (
    tarea_id                BIGINT       NOT NULL REFERENCES tarea(id) ON DELETE CASCADE,
    hijo_id                 BIGINT       NOT NULL REFERENCES miembro(id) ON DELETE CASCADE,
    PRIMARY KEY (tarea_id, hijo_id)
);
CREATE INDEX tarea_hijo_hijo_idx ON tarea_hijo(hijo_id);

-- Cada vez que un hijo tiene que hacer una tarea (una por día en las
-- periódicas). Se crean de forma perezosa al consultar las tareas del día.
CREATE TABLE asignacion_tarea (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id              BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    tarea_id                BIGINT       NOT NULL,
    hijo_id                 BIGINT       NOT NULL,
    fecha                   DATE         NOT NULL,
    -- Recompensa pactada al crear la asignación: si luego cambia la tarea, se
    -- paga lo pactado.
    recompensa              BIGINT       NOT NULL CHECK (recompensa > 0),
    estado                  VARCHAR(12)  NOT NULL DEFAULT 'PENDIENTE' CHECK (estado IN (
                                'PENDIENTE', 'HECHA', 'APROBADA', 'RECHAZADA', 'CADUCADA')),
    hecha_en                TIMESTAMPTZ,              -- última entrega
    movimiento_id           BIGINT       UNIQUE REFERENCES movimiento(id),  -- un pago, una tarea
    version                 INTEGER      NOT NULL DEFAULT 0,   -- bloqueo optimista (dos padres a la vez)
    CONSTRAINT asignacion_dia_uq UNIQUE (tarea_id, hijo_id, fecha),
    CONSTRAINT aprobada_con_pago CHECK ((estado = 'APROBADA') = (movimiento_id IS NOT NULL)),
    CONSTRAINT asignacion_tarea_fk FOREIGN KEY (familia_id, tarea_id)
        REFERENCES tarea(familia_id, id) ON DELETE CASCADE,
    CONSTRAINT asignacion_hijo_fk FOREIGN KEY (familia_id, hijo_id)
        REFERENCES miembro(familia_id, id) ON DELETE CASCADE
);
CREATE INDEX asignacion_hijo_idx ON asignacion_tarea(hijo_id, fecha DESC);
CREATE INDEX asignacion_por_revisar_idx ON asignacion_tarea(familia_id) WHERE estado = 'HECHA';

-- Historial de revisiones (POST .../asignaciones/{id}/revisiones): una tarea
-- rechazada y rehecha conserva cada revisión.
CREATE TABLE revision_tarea (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    asignacion_id           BIGINT       NOT NULL REFERENCES asignacion_tarea(id) ON DELETE CASCADE,
    resultado               VARCHAR(10)  NOT NULL CHECK (resultado IN ('APROBADA', 'RECHAZADA')),
    comentario              VARCHAR(280),
    revisada_por            BIGINT       NOT NULL REFERENCES miembro(id) DEFERRABLE INITIALLY DEFERRED,
    revisada_en             TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX revision_tarea_asignacion_idx ON revision_tarea(asignacion_id, revisada_en);
-- Solo una revisión aprobada por asignación.
CREATE UNIQUE INDEX revision_tarea_una_aprobada_idx ON revision_tarea(asignacion_id)
    WHERE resultado = 'APROBADA';

-- -----------------------------------------------------------------------------
-- 6. Tienda, compras y dinero real (RF-14..16, RF-35, RF-36)
-- -----------------------------------------------------------------------------

CREATE TABLE plantilla_recompensa (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre                  VARCHAR(80)  NOT NULL,
    tipo                    VARCHAR(12)  NOT NULL CHECK (tipo IN ('REGALO', 'DINERO_REAL', 'ACTIVIDAD')),
    categoria_id            BIGINT       NOT NULL REFERENCES categoria(id),  -- (V5)
    precio_sugerido         BIGINT       NOT NULL CHECK (precio_sugerido > 0),
    precio_euros            NUMERIC(8,2) CHECK (precio_euros > 0),            -- (V5) solo DINERO_REAL
    icono                   VARCHAR(40)  NOT NULL DEFAULT 'recompensa',
    CONSTRAINT euros_solo_dinero_real CHECK ((tipo = 'DINERO_REAL') = (precio_euros IS NOT NULL))
);

CREATE TABLE recompensa (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id              BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    nombre                  VARCHAR(80)  NOT NULL,
    descripcion             VARCHAR(500),
    tipo                    VARCHAR(12)  NOT NULL CHECK (tipo IN ('REGALO', 'DINERO_REAL', 'ACTIVIDAD')),
    categoria_id            BIGINT       NOT NULL REFERENCES categoria(id),
    precio                  BIGINT       NOT NULL CHECK (precio > 0),  -- en monedas
    -- (V6) Precio teórico con decimales que sube la inflación (RF-17); precio es su
    -- redondeo. NULL = igual a precio.
    precio_exacto           NUMERIC(16,4) CHECK (precio_exacto > 0),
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

-- Inflación de la tienda (RF-17): porcentaje mensual en puntos básicos.
CREATE TABLE regla_inflacion (
    familia_id              BIGINT       PRIMARY KEY REFERENCES familia(id) ON DELETE CASCADE,
    tipo_mensual_pb         INTEGER      NOT NULL CHECK (tipo_mensual_pb BETWEEN 1 AND 2000),
    activa                  BOOLEAN      NOT NULL DEFAULT TRUE,
    activa_desde            TIMESTAMPTZ  NOT NULL DEFAULT now()   -- (V6)
);

-- -----------------------------------------------------------------------------
-- 7. Presupuesto semanal (RF-21)
-- -----------------------------------------------------------------------------

CREATE TABLE presupuesto (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id              BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    hijo_id                 BIGINT       NOT NULL,
    semana                  DATE         NOT NULL,   -- lunes de la semana
    cumplido                BOOLEAN,                 -- se rellena al cerrar la semana
    creado_en               TIMESTAMPTZ  NOT NULL DEFAULT now(),  -- V8: solo da XP si se planificó antes de gastar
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
-- 8. Experiencia, niveles y logros (RF-22, RF-23)
-- -----------------------------------------------------------------------------

-- Libro de experiencia, también de solo inserción: explica por qué se tiene
-- cada punto y permite recalcular el nivel si cambian las reglas.
CREATE TABLE evento_experiencia (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- (V6) familia_id, como toda tabla con datos de una familia: borrar_familia()
    -- puede borrar este libro, y solo el de esa familia.
    familia_id              BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    miembro_id              BIGINT       NOT NULL,
    puntos                  INTEGER      NOT NULL CHECK (puntos > 0),
    motivo                  VARCHAR(40)  NOT NULL,  -- 'TAREA_APROBADA', 'META_CUMPLIDA', 'SEMANA_EN_PRESUPUESTO'...
    origen_tipo             VARCHAR(30),
    origen_id               BIGINT,
    creado_en               TIMESTAMPTZ  NOT NULL DEFAULT now(),
    -- No dar dos veces la misma XP, tampoco si no tiene origen (NULL).
    CONSTRAINT evento_experiencia_uq UNIQUE NULLS NOT DISTINCT (miembro_id, motivo, origen_tipo, origen_id),
    CONSTRAINT evento_experiencia_miembro_fk FOREIGN KEY (familia_id, miembro_id)
        REFERENCES miembro(familia_id, id) ON DELETE CASCADE
);
CREATE INDEX evento_experiencia_miembro_idx ON evento_experiencia(miembro_id, creado_en DESC);

-- Igual que el libro contable: solo se borra dentro de borrar_familia().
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
-- 8b. Retos semanales (RF-24, nuevo en V6)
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

-- Felicitaciones (V11): un adulto felicita a un hijo con una frase hecha o un
-- texto propio. El hijo solo lo lee (no se guarda texto libre del menor). Se
-- borran al año, con la baja del hijo y con borrar_familia() (cascada).
CREATE TABLE felicitacion (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id  BIGINT        NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    hijo_id     BIGINT        NOT NULL,
    autor_id    BIGINT        NOT NULL,
    texto       VARCHAR(140)  NOT NULL CHECK (length(btrim(texto)) > 0),
    -- V24: por qué se felicita, dicho al hijo («Has llenado tu hucha «Bici»»); lo escribe la app del adulto.
    motivo      VARCHAR(140)  CHECK (motivo IS NULL OR length(btrim(motivo)) > 0),
    creada_en   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    leida_en    TIMESTAMPTZ,
    CONSTRAINT felicitacion_hijo_fk FOREIGN KEY (familia_id, hijo_id)
        REFERENCES miembro(familia_id, id) ON DELETE CASCADE,
    CONSTRAINT felicitacion_autor_fk FOREIGN KEY (familia_id, autor_id)
        REFERENCES miembro(familia_id, id) ON DELETE CASCADE,
    CONSTRAINT felicitacion_leida_despues CHECK (leida_en IS NULL OR leida_en >= creada_en)
);
CREATE INDEX felicitacion_hijo_idx ON felicitacion(hijo_id, creada_en DESC);
CREATE INDEX felicitacion_creada_idx ON felicitacion(creada_en);

-- -----------------------------------------------------------------------------
-- 9. Cuestionario de conocimientos antes y después (RF-44, evaluación)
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
    CONSTRAINT intento_aciertos_max CHECK (aciertos <= total)   -- (V6)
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
-- 10. Datos iniciales
-- -----------------------------------------------------------------------------

INSERT INTO etapa (numero, nombre, edad_minima, nivel_minimo) VALUES
    (1, 'Mi primer dinero',          8,  1),
    (2, 'Aprendo a planificar',      9,  5),
    (3, 'Mi dinero crece',          11, 10),
    (4, 'Riesgo y recompensa',      13, 16),
    (5, 'Hacia la vida adulta',     16, 22);

INSERT INTO mecanica (codigo, nombre, concepto, area_pisa, etapa, nivel_minimo, implementada) VALUES
    ('TAREAS',            'Tareas con recompensa',        'Ingreso por trabajo',      'DT', 1, 1,  TRUE),
    ('PAGA',              'Paga periódica',               'Ingreso regular',          'DT', 1, 1,  TRUE),
    ('MONEDERO',          'Monedero e historial',         'Registro de gastos',       'DT', 1, 1,  TRUE),
    ('TIENDA',            'Tienda familiar',              'Coste de oportunidad',     'DT', 1, 1,  TRUE),
    ('HUCHA_META',        'Hucha con meta',               'Ahorro con objetivo',      'PG', 1, 2,  TRUE),
    ('HUCHA_SOLIDARIA',   'Hucha solidaria',              'Donación',                 'PF', 1, 3,  FALSE),
    ('INTERES_SIMPLE',    'Interés simple',               'Interés',                  'RR', 2, 5,  TRUE),
    ('HUCHA_BLOQUEADA',   'Hucha bloqueada',              'Gratificación diferida',   'PG', 2, 6,  TRUE),
    ('PRESUPUESTO',       'Presupuesto semanal',          'Presupuesto',              'PG', 2, 6,  TRUE),
    ('LISTA_DESEOS',      'Lista de deseos con espera',   'Compra impulsiva',         'DT', 2, 7,  FALSE),
    ('COMPARAR_PRECIOS',  'Comparar precios',             'Precio unitario',          'DT', 2, 7,  FALSE),
    ('OFERTA_DEMANDA',    'Oferta y demanda',             'Precio y escasez',         'PF', 2, 8,  FALSE),
    ('TRANSFERENCIAS',    'Transferencias entre hermanos','Pagos',                    'DT', 2, 5,  TRUE),
    ('INTERES_COMPUESTO', 'Interés compuesto',            'Interés compuesto',        'RR', 3, 10, TRUE),
    ('INFLACION',         'Inflación',                    'Poder adquisitivo',        'PF', 3, 11, TRUE),
    ('PRESTAMOS',         'Préstamos entre hermanos',     'Crédito y negociación',    'RR', 3, 12, FALSE),
    ('ADELANTO_PAGA',     'Adelanto de paga',             'Deuda',                    'RR', 3, 12, FALSE),
    ('ESTADO_FAMILIAR',   'El Estado familiar',           'Impuestos y bienes comunes','PF', 3, 13, FALSE),
    ('SERVICIOS',         'Mis servicios',                'Emprendimiento',           'DT', 3, 13, FALSE),
    ('SUSCRIPCIONES',     'Suscripciones',                'Gasto recurrente',         'PG', 3, 14, FALSE);

INSERT INTO categoria (familia_id, codigo, nombre, icono) VALUES
    (NULL, 'CAPRICHOS',   'Chuches y caprichos', 'caramelo'),
    (NULL, 'JUGUETES',    'Juguetes y juegos',   'mando'),
    (NULL, 'OCIO',        'Ocio y actividades',  'entrada'),
    (NULL, 'TECNOLOGIA',  'Tecnología',          'movil'),
    (NULL, 'ROPA',        'Ropa',                'camiseta'),
    (NULL, 'REGALOS',     'Regalos para otros',  'regalo'),
    (NULL, 'DINERO_REAL', 'Dinero real',         'euro'),
    (NULL, 'OTROS',       'Otros',               'categoria');

INSERT INTO plantilla_tarea (titulo, grupo, recompensa_sugerida, icono) VALUES
    ('Hacer la cama',            'recoger',   5,  'cama'),
    ('Recoger la habitación',    'recoger',   10, 'caja'),
    ('Poner el lavavajillas',    'cocina',    10, 'platos'),
    ('Poner y quitar la mesa',   'cocina',    5,  'mesa'),
    ('Ayudar a cocinar',         'cocina',    15, 'sarten'),
    ('Limpiar el baño',          'limpieza',  20, 'cubo'),
    ('Pasar la aspiradora',      'limpieza',  15, 'aspiradora'),
    ('Comprar el pan',           'recados',   5,  'pan'),
    ('Sacar la basura',          'recados',   5,  'basura'),
    ('Cortar el césped',         'jardin',    25, 'planta');

INSERT INTO plantilla_recompensa (nombre, tipo, categoria_id, precio_sugerido, precio_euros, icono)
SELECT v.nombre, v.tipo, c.id, v.precio, v.euros, v.icono
FROM (VALUES
    ('Helado',                          'REGALO',      'CAPRICHOS',   20,  NULL::NUMERIC, 'helado'),
    ('Sobre de cromos',                 'REGALO',      'JUGUETES',    15,  NULL,          'cromos'),
    ('30 minutos extra de consola',     'ACTIVIDAD',   'OCIO',        25,  NULL,          'mando'),
    ('Elegir la cena del viernes',      'ACTIVIDAD',   'OCIO',        30,  NULL,          'pizza'),
    ('Ir al cine',                      'ACTIVIDAD',   'OCIO',        120, NULL,          'entrada'),
    ('5 € en mano',                     'DINERO_REAL', 'DINERO_REAL', 50,  5.00,          'euro'))
    AS v(nombre, tipo, codigo, precio, euros, icono)
JOIN categoria c ON c.codigo = v.codigo;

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


-- =============================================================================
-- Ampliaciones posteriores (V7 y V12 a V20)
--
-- Lo de abajo son las migraciones de Flyway en orden, para que este fichero siga
-- dando el esquema completo de una vez. De la V7 solo va el cambio de la tabla
-- pregunta (sus preguntas se cargan en la migración). En la V16 y la V19 se ha
-- quitado la redefinición del CHECK de tipos de movimiento y de la función
-- movimiento_aplicar_saldos(): la V20 la redefine con todos los tipos.
-- =============================================================================

-- V7 · Preguntas de conocimiento y de hábitos
ALTER TABLE pregunta
    ADD COLUMN tipo VARCHAR(12) NOT NULL DEFAULT 'CONOCIMIENTO'
        CHECK (tipo IN ('CONOCIMIENTO', 'HABITO')),
    ALTER COLUMN opcion_correcta DROP NOT NULL,
    ADD CONSTRAINT correcta_segun_tipo CHECK ((tipo = 'CONOCIMIENTO') = (opcion_correcta IS NOT NULL));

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

-- =============================================================================
-- V13 · Lista de deseos con espera (mecánica LISTA_DESEOS, concepto «compra impulsiva»)
--
-- El hijo apunta en su lista algo de la tienda que quiere. Desde ese momento no lo
-- puede comprar hasta que pasen los días de espera de la familia (por defecto 2,
-- de 1 a 7, los decide un adulto): es la «regla de las 24 horas» de los consejos de
-- consumo, alargada. Pasada la espera, la app le pregunta «¿Lo sigues queriendo?»:
--   * si lo compra, el deseo queda COMPRADO y enlazado con la compra;
--   * si lo quita, queda DESCARTADO y cuenta como monedas que no ha gastado por
--     pensárselo (logro «Me lo he pensado»).
-- Se guarda el estado (no se borra) para poder enseñar esas monedas.
-- =============================================================================

ALTER TABLE familia
    ADD COLUMN dias_espera_deseos INTEGER NOT NULL DEFAULT 2 CHECK (dias_espera_deseos BETWEEN 1 AND 7);

CREATE TABLE deseo (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id      BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    hijo_id         BIGINT       NOT NULL,
    recompensa_id   BIGINT       NOT NULL,
    precio_apuntado BIGINT       NOT NULL CHECK (precio_apuntado > 0),   -- lo que costaba al apuntarlo
    creado_en       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    disponible_en   TIMESTAMPTZ  NOT NULL,
    estado          VARCHAR(10)  NOT NULL DEFAULT 'ESPERANDO' CHECK (estado IN ('ESPERANDO', 'COMPRADO', 'DESCARTADO')),
    compra_id       BIGINT,
    resuelto_en     TIMESTAMPTZ,
    CONSTRAINT deseo_espera_positiva CHECK (disponible_en > creado_en),
    CONSTRAINT deseo_resuelto CHECK ((estado = 'ESPERANDO') = (resuelto_en IS NULL)),
    CONSTRAINT deseo_compra_enlazada CHECK ((estado = 'COMPRADO') = (compra_id IS NOT NULL)),
    CONSTRAINT deseo_hijo_fk FOREIGN KEY (familia_id, hijo_id) REFERENCES miembro(familia_id, id) ON DELETE CASCADE,
    CONSTRAINT deseo_recompensa_fk FOREIGN KEY (familia_id, recompensa_id) REFERENCES recompensa(familia_id, id),
    CONSTRAINT deseo_compra_fk FOREIGN KEY (familia_id, compra_id) REFERENCES compra(familia_id, id)
);
-- Un mismo deseo no se apunta dos veces mientras espera.
CREATE UNIQUE INDEX deseo_uno_esperando_idx ON deseo(hijo_id, recompensa_id) WHERE estado = 'ESPERANDO';
CREATE INDEX deseo_familia_idx ON deseo(familia_id);

INSERT INTO logro (codigo, nombre, descripcion, concepto, area_pisa, puntos, icono) VALUES
    ('DESEO_PENSADO', 'Me lo he pensado', 'Quita de tu lista de deseos algo que, tras esperar, ya no querías', 'Compra impulsiva', 'DT', 30, 'lista');

UPDATE mecanica SET implementada = TRUE WHERE codigo = 'LISTA_DESEOS';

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

-- =============================================================================
-- V15 · Suscripciones (mecánica SUSCRIPCIONES, concepto «gasto recurrente»)
--
-- Un adulto marca una recompensa de la tienda como suscripción: su precio es por
-- semana. El hijo se suscribe y paga la primera semana en ese momento; después se
-- cobra sola cada lunes del monedero, al precio que tenga entonces (si sube por la
-- inflación, la suscripción también). Cada cobro es una compra normal, que el adulto
-- entrega como cualquier otra. Si un lunes no le llega el saldo, la suscripción queda
-- PAUSADA hasta que el hijo la reactive (y pague esa semana). Se da de baja cuando
-- quiera (CANCELADA). La app le enseña lo que suma: 5 a la semana son unas 20 al
-- mes y 260 al año.
-- =============================================================================

ALTER TABLE recompensa ADD COLUMN suscripcion BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE suscripcion (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id      BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    hijo_id         BIGINT       NOT NULL,
    recompensa_id   BIGINT       NOT NULL,
    estado          VARCHAR(10)  NOT NULL DEFAULT 'ACTIVA' CHECK (estado IN ('ACTIVA', 'PAUSADA', 'CANCELADA')),
    proximo_cobro   DATE         NOT NULL,                  -- lunes, en la zona de la familia
    creada_en       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    cancelada_en    TIMESTAMPTZ,
    CONSTRAINT suscripcion_cancelada CHECK ((estado = 'CANCELADA') = (cancelada_en IS NOT NULL)),
    CONSTRAINT suscripcion_hijo_fk FOREIGN KEY (familia_id, hijo_id) REFERENCES miembro(familia_id, id) ON DELETE CASCADE,
    CONSTRAINT suscripcion_recompensa_fk FOREIGN KEY (familia_id, recompensa_id) REFERENCES recompensa(familia_id, id),
    CONSTRAINT suscripcion_familia_uq UNIQUE (familia_id, id)
);
-- Una sola suscripción viva por hijo y recompensa.
CREATE UNIQUE INDEX suscripcion_viva_idx ON suscripcion(hijo_id, recompensa_id) WHERE estado <> 'CANCELADA';
CREATE INDEX suscripcion_cobro_idx ON suscripcion(proximo_cobro) WHERE estado = 'ACTIVA';
CREATE INDEX suscripcion_familia_idx ON suscripcion(familia_id);

-- Cada cobro semanal es una compra de la suscripción.
ALTER TABLE compra ADD COLUMN suscripcion_id BIGINT;
ALTER TABLE compra ADD CONSTRAINT compra_suscripcion_fk FOREIGN KEY (familia_id, suscripcion_id)
    REFERENCES suscripcion(familia_id, id);
CREATE INDEX compra_suscripcion_idx ON compra(suscripcion_id) WHERE suscripcion_id IS NOT NULL;

INSERT INTO logro (codigo, nombre, descripcion, concepto, area_pisa, puntos, icono) VALUES
    ('SIN_ATADURAS', 'Sin ataduras', 'Date de baja de una suscripción que ya has pagado alguna semana', 'Gasto recurrente', 'PG', 30, 'tijeras');

UPDATE mecanica SET implementada = TRUE WHERE codigo = 'SUSCRIPCIONES';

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

-- (CHECK de tipos de movimiento: ver la V20)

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
-- (función movimiento_aplicar_saldos(): ver la V20)

INSERT INTO logro (codigo, nombre, descripcion, concepto, area_pisa, puntos, icono) VALUES
    ('PRIMER_SERVICIO', 'Mi primer negocio', 'Cobra por primera vez un servicio que has ofrecido tú', 'Emprendimiento', 'DT', 40, 'maletin');

UPDATE mecanica SET implementada = TRUE WHERE codigo = 'SERVICIOS';

-- =============================================================================
-- V17 · Oferta y demanda (mecánica OFERTA_DEMANDA, concepto «precio y escasez»)
--
-- No cambia el esquema: las existencias ya estaban en recompensa (V4, NULL =
-- ilimitadas). Lo nuevo es la regla, que aplica el servidor al vender (Escasez):
-- cuando quedan 2 o menos, la recompensa cuesta un 20 % más para los hijos que
-- tienen la mecánica; agotada, no se vende hasta que un adulto reponga. El precio
-- guardado sigue siendo el de base, así que reponer lo devuelve a su valor.
-- Sin logro: comprar cuando algo escasea es justo cuando sale más caro.
-- =============================================================================

UPDATE mecanica SET implementada = TRUE WHERE codigo = 'OFERTA_DEMANDA';

-- =============================================================================
-- V18 · Comparar precios (mecánica COMPARAR_PRECIOS, concepto «precio unitario»)
--
-- Dos partes:
--   * Packs: una recompensa puede venderse también en pack (5 cromos por 12 en vez
--     de 1 por 3). La app enseña cuánto sale cada unidad y si de verdad ahorra; el
--     pack no siempre es más barato, y comprar 5 solo compensa si se van a usar.
--     La compra guarda cuántas unidades se llevó.
--   * Comparación del día: cada día el hijo puede responder «¿cuál sale más barato
--     por unidad?» entre dos ofertas que genera el servidor. Acertar da experiencia;
--     cinco aciertos, el logro «Ojo de comprador».
-- =============================================================================

ALTER TABLE recompensa
    ADD COLUMN pack_unidades INTEGER CHECK (pack_unidades BETWEEN 2 AND 100),
    ADD COLUMN pack_precio   BIGINT  CHECK (pack_precio > 0),
    ADD CONSTRAINT recompensa_pack_completo CHECK ((pack_unidades IS NULL) = (pack_precio IS NULL)),
    ADD CONSTRAINT recompensa_pack_sin_suscripcion CHECK (pack_unidades IS NULL OR NOT suscripcion);

ALTER TABLE compra ADD COLUMN unidades INTEGER NOT NULL DEFAULT 1 CHECK (unidades >= 1);

CREATE TABLE comparacion (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id      BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    hijo_id         BIGINT       NOT NULL,
    dia             DATE         NOT NULL,
    producto        VARCHAR(40)  NOT NULL,
    unidades_a      INTEGER      NOT NULL CHECK (unidades_a > 0),
    precio_a        BIGINT       NOT NULL CHECK (precio_a > 0),
    unidades_b      INTEGER      NOT NULL CHECK (unidades_b > 0),
    precio_b        BIGINT       NOT NULL CHECK (precio_b > 0),
    respuesta       CHAR(1)      CHECK (respuesta IN ('A', 'B')),
    acertada        BOOLEAN,
    respondida_en   TIMESTAMPTZ,
    CONSTRAINT comparacion_respondida CHECK ((respuesta IS NULL) = (acertada IS NULL)
                                             AND (respuesta IS NULL) = (respondida_en IS NULL)),
    -- Nunca empate: una de las dos es más barata por unidad.
    CONSTRAINT comparacion_sin_empate CHECK (precio_a * unidades_b <> precio_b * unidades_a),
    CONSTRAINT comparacion_un_dia UNIQUE (hijo_id, dia),
    CONSTRAINT comparacion_hijo_fk FOREIGN KEY (familia_id, hijo_id) REFERENCES miembro(familia_id, id) ON DELETE CASCADE
);
CREATE INDEX comparacion_familia_idx ON comparacion(familia_id);

INSERT INTO logro (codigo, nombre, descripcion, concepto, area_pisa, puntos, icono) VALUES
    ('OJO_COMPRADOR', 'Ojo de comprador', 'Acierta cinco comparaciones de precio por unidad', 'Precio unitario', 'DT', 30, 'lupa');

UPDATE mecanica SET implementada = TRUE WHERE codigo = 'COMPARAR_PRECIOS';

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

-- (CHECK de tipos de movimiento: ver la V20)

-- IMPUESTO: del monedero del hijo al bote. GASTO_COMUN: del bote al banco de la familia.
-- (función movimiento_aplicar_saldos(): ver la V20)

INSERT INTO logro (codigo, nombre, descripcion, concepto, area_pisa, puntos, icono) VALUES
    ('BIEN_COMUN', 'Lo que es de todos', 'La familia gasta el bote común al que has aportado', 'Impuestos y bienes comunes', 'PF', 30, 'casa');

UPDATE mecanica SET implementada = TRUE WHERE codigo = 'ESTADO_FAMILIAR';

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
