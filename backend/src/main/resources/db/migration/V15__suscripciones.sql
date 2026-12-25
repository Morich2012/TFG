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
