-- =============================================================================
-- V24 · Mejoras del 28 dic: el motivo de cada felicitación
-- La app del adulto guarda por qué felicita («Has llenado tu hucha «Bici»»), para
-- que el hijo lo vea junto al mensaje: «Has llenado tu hucha «Bici» y mamá te ha
-- felicitado así». Es opcional: desde la ficha del hijo se felicita sin motivo.
-- Lo escribe la app del adulto, no el menor.
-- =============================================================================

ALTER TABLE felicitacion
    ADD COLUMN motivo VARCHAR(140) CHECK (motivo IS NULL OR length(btrim(motivo)) > 0);
