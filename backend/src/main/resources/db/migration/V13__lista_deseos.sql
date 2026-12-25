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
