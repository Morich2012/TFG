-- =============================================================================
-- V10 · Hucha bloqueada (RF-20)
--
-- El premio por esperar se fija al bloquear, con el saldo de ese momento: lo que
-- el hijo ve es lo que cobra. Si se calculara al final con el saldo de entonces,
-- bastaría con bloquear una hucha casi vacía y llenarla el último día.
--   * cuenta.bonificacion_bloqueo_pb guarda los puntos básicos totales (semanales
--     por semanas completas) y cuenta.bonificacion_prometida, las monedas.
--   * familia.bloqueo_pb_semanal pasa a valer 100 (1 % por semana) por defecto:
--     hasta ahora no había forma de cambiarlo y valía 0 en todas las familias.
-- =============================================================================

ALTER TABLE cuenta
    ADD COLUMN bonificacion_prometida BIGINT CHECK (bonificacion_prometida >= 0);

UPDATE cuenta
   SET bonificacion_prometida = 0, bonificacion_bloqueo_pb = coalesce(bonificacion_bloqueo_pb, 0)
 WHERE bloqueada_hasta IS NOT NULL;

ALTER TABLE cuenta
    DROP CONSTRAINT campos_de_hucha,
    ADD CONSTRAINT campos_de_hucha CHECK (tipo = 'HUCHA' OR
        (meta IS NULL AND fecha_objetivo IS NULL AND bloqueada_hasta IS NULL
         AND bonificacion_bloqueo_pb IS NULL AND bonificacion_prometida IS NULL)),
    ADD CONSTRAINT bloqueo_completo CHECK (
        (bloqueada_hasta IS NULL) = (bonificacion_prometida IS NULL)
        AND (bloqueada_hasta IS NULL) = (bonificacion_bloqueo_pb IS NULL));

ALTER TABLE familia ALTER COLUMN bloqueo_pb_semanal SET DEFAULT 100;
UPDATE familia SET bloqueo_pb_semanal = 100 WHERE bloqueo_pb_semanal = 0;
