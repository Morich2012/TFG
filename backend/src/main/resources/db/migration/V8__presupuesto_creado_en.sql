-- =============================================================================
-- V8 · Iteración 4, bloque 5: presupuesto semanal (RF-21, CU-24, CU-25)
-- Cuándo se hizo cada presupuesto. Una semana dentro del presupuesto solo da
-- experiencia y logros si se planificó antes de gastar: si no, bastaría con
-- hacer el presupuesto el domingo con lo ya gastado.
-- =============================================================================

ALTER TABLE presupuesto ADD COLUMN creado_en TIMESTAMPTZ NOT NULL DEFAULT now();
