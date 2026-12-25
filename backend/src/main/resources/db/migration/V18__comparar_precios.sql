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
