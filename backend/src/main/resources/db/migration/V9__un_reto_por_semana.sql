-- =============================================================================
-- V9 · Iteración 4, bloque 6: retos semanales (RF-24)
-- Un reto por hijo y semana, como dice el diseño (modelo-datos.md): un solo
-- objetivo claro. Los retirados y los caducados no cuentan, para poder proponer
-- otro en su lugar.
-- =============================================================================

CREATE UNIQUE INDEX reto_uno_por_semana ON reto (hijo_id, semana)
    WHERE estado NOT IN ('RETIRADO', 'CADUCADO');
