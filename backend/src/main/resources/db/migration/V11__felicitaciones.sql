-- =============================================================================
-- V11 · Iteración 4, bloque 8: felicitaciones de los adultos a un hijo
-- Un mensaje corto (una frase hecha de la app o un texto propio) por algo que
-- ha conseguido. El hijo solo lo lee: no responde, para no guardar texto libre
-- del menor. Se borra:
--   * al cumplir un año (ServicioFelicitaciones, cada día),
--   * con la baja del hijo (el miembro se anonimiza, sus felicitaciones se borran),
--   * con borrar_familia() (cascada desde familia).
-- =============================================================================

CREATE TABLE felicitacion (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id  BIGINT        NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    hijo_id     BIGINT        NOT NULL,
    autor_id    BIGINT        NOT NULL,
    texto       VARCHAR(140)  NOT NULL CHECK (length(btrim(texto)) > 0),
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
