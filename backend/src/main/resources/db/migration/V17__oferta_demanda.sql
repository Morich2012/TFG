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
