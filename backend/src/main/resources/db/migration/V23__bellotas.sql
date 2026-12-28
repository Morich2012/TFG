-- =============================================================================
-- V23 · La moneda de la app pasa a llamarse «bellota»
--
-- La ardilla es la protagonista de la app y las huchas son tarros de bellotas, así
-- que la moneda también es la bellota (decisión del 28 dic 2026). Solo cambian los
-- textos que ve la familia; las columnas y la API siguen hablando de «monedas»
-- (monedas_por_euro, precio en monedas...), que es la unidad de cuenta del diseño.
--
-- Los textos de los vídeos del catálogo (V21) no se tocan: allí «monedas y
-- billetes» es el dinero de verdad.
-- =============================================================================

ALTER TABLE familia ALTER COLUMN nombre_moneda SET DEFAULT 'bellotas';
UPDATE familia SET nombre_moneda = 'bellotas' WHERE nombre_moneda = 'monedas';

-- \m y \M son los límites de palabra de PostgreSQL: «moneda» y «monedas», no «monedero».
UPDATE logro
   SET descripcion = regexp_replace(descripcion, '\mmoneda(s?)\M', 'bellota\1', 'g')
 WHERE descripcion ~ '\mmonedas?\M';

UPDATE pregunta
   SET enunciado = regexp_replace(enunciado, '\mmoneda(s?)\M', 'bellota\1', 'g')
 WHERE enunciado ~ '\mmonedas?\M';

UPDATE pregunta
   SET opciones = regexp_replace(opciones::text, '\mmoneda(s?)\M', 'bellota\1', 'g')::jsonb
 WHERE opciones::text ~ '\mmonedas?\M';
