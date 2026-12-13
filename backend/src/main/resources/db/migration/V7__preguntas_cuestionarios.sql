-- =============================================================================
-- V7: preguntas de los cuestionarios de conocimientos (RF-44, evaluación)
--
-- Dos cuestionarios, uno para hijos y otro para adultos. Cada miembro responde el
-- suyo al empezar (INICIAL) y otra vez al final de la prueba con familias (FINAL);
-- la diferencia de aciertos por área PISA es uno de los resultados del TFG.
--
-- Fuentes (las preguntas están traducidas y adaptadas, no copiadas):
--  - Adultos: preguntas de conocimiento financiero de la encuesta OCDE/INFE
--    (OECD/INFE 2022 Toolkit for Measuring Financial Literacy and Financial
--    Inclusion; OECD/INFE 2023 International Survey of Adult Financial Literacy),
--    pasadas a euros. Solo esas siete, para poder comparar con la encuesta.
--  - Hijos: preguntas propias, sencillas, siguiendo las cuatro áreas de contenido
--    del marco de competencia financiera de PISA 2022 (DT dinero y transacciones,
--    PG planificación y gestión, RR riesgo y recompensa, PF panorama financiero).
--
-- opcion_correcta cuenta desde 0. La API nunca la devuelve.
-- =============================================================================

INSERT INTO cuestionario (codigo, titulo, destinatario) VALUES
    ('CONOCIMIENTOS_HIJOS',   '¿Cuánto sabes del dinero?',       'HIJO'),
    ('CONOCIMIENTOS_ADULTOS', 'Cuestionario de conocimientos financieros', 'ADULTO');

INSERT INTO pregunta (cuestionario_id, orden, enunciado, area_pisa, opciones, opcion_correcta)
SELECT c.id, p.orden, p.enunciado, p.area_pisa, p.opciones::jsonb, p.opcion_correcta
  FROM cuestionario c
  JOIN (VALUES
    -- Dinero y transacciones
    (1, 'Tienes 10 monedas y compras un cuaderno que cuesta 4. ¿Cuántas monedas te quedan?', 'DT',
        '["4", "6", "10", "14"]', 1),
    (2, 'Pagas con un billete de 5 € algo que cuesta 3 €. ¿Cuánto te tienen que devolver?', 'DT',
        '["1 €", "3 €", "2 €", "8 €"]', 2),
    (3, 'Un paquete de 2 galletas cuesta 1 € y uno de 6 galletas cuesta 2 €. ¿Cuál sale más barato por cada galleta?', 'DT',
        '["El de 2 galletas", "El de 6 galletas", "Cuestan lo mismo"]', 1),
    -- Planificación y gestión
    (4, 'Quieres un juego que cuesta 20 monedas y ahorras 5 cada semana. ¿Cuántas semanas tardarás en tenerlo?', 'PG',
        '["2", "4", "5", "20"]', 1),
    (5, '¿Qué es un presupuesto?', 'PG',
        '["Una lista de cosas que quieres", "El dinero que te sobra al final del mes", "Un plan de cuánto vas a gastar y cuánto vas a ahorrar", "Un tipo de tienda"]', 2),
    (6, 'Tienes 10 monedas. Si te las gastas hoy en chucherías, ¿qué pasa con el cómic que querías comprar con ellas?', 'PG',
        '["Que ya no puedes comprarlo con ese dinero", "Que puedes comprar las dos cosas", "Que el dinero vuelve mañana"]', 0),
    -- Riesgo y recompensa
    (7, 'Guardas 100 monedas en una hucha que te da un 10 % de interés al año. Si no las tocas, ¿cuántas tendrás dentro de un año?', 'RR',
        '["90", "100", "110", "200"]', 2),
    (8, 'Un compañero te dice que, si le das tus ahorros, mañana te devuelve el doble. ¿Qué es lo más sensato?', 'RR',
        '["Dárselos todos, porque ganarás mucho", "Desconfiar: cuando te prometen ganar mucho, también puedes perderlo todo", "Dárselos, porque es tu compañero"]', 1),
    (9, '¿Por qué es buena idea no llevar todo tu dinero encima cuando sales?', 'RR',
        '["Porque así tienes más dinero", "No es buena idea: es mejor llevarlo todo", "Porque si lo pierdes, no lo pierdes todo"]', 2),
    -- Panorama financiero
    (10, 'Si los precios de las cosas suben y tu paga sigue igual, ¿qué ocurre?', 'PF',
        '["Puedes comprar más cosas", "Puedes comprar menos cosas", "Puedes comprar las mismas cosas"]', 1),
    (11, '¿De dónde sale normalmente el dinero que gana una familia?', 'PF',
        '["Del trabajo de los adultos", "Del cajero automático, que lo regala", "Del banco, que lo fabrica para cada familia"]', 0),
    (12, '¿Para qué sirven los impuestos?', 'PF',
        '["Para que las tiendas ganen más", "Para pagar cosas de todos, como colegios y hospitales", "No sirven para nada"]', 1)
  ) AS p(orden, enunciado, area_pisa, opciones, opcion_correcta) ON TRUE
 WHERE c.codigo = 'CONOCIMIENTOS_HIJOS';

INSERT INTO pregunta (cuestionario_id, orden, enunciado, area_pisa, opciones, opcion_correcta)
SELECT c.id, p.orden, p.enunciado, p.area_pisa, p.opciones::jsonb, p.opcion_correcta
  FROM cuestionario c
  JOIN (VALUES
    -- OCDE/INFE: valor del dinero en el tiempo
    (1, 'Cinco hermanos reciben un regalo de 1.000 € para repartir. Si tienen que esperar un año para cobrar su parte y la inflación es del 2 %, dentro de un año podrán comprar…', 'PF',
        '["Más de lo que podrían comprar hoy", "Lo mismo", "Menos de lo que podrían comprar hoy", "Depende de lo que quieran comprar"]', 2),
    -- OCDE/INFE: interés de un préstamo
    (2, 'Presta 25 € a un amigo una tarde y él le devuelve 25 € al día siguiente. ¿Cuánto interés ha pagado su amigo?', 'DT',
        '["0 €", "1 €", "25 €", "No se puede saber"]', 0),
    -- OCDE/INFE: interés simple
    (3, 'Ingresa 100 € en una cuenta de ahorro que da un 2 % de interés al año, sin comisiones. Si no ingresa ni saca nada, ¿cuánto habrá en la cuenta al final del primer año, contando el interés?', 'RR',
        '["100 €", "102 €", "110 €", "120 €"]', 1),
    -- OCDE/INFE: interés compuesto
    (4, 'Con la misma cuenta (100 € al 2 % anual) y sin tocar el dinero, ¿cuánto habrá al cabo de cinco años?', 'RR',
        '["Más de 110 €", "Exactamente 110 €", "Menos de 110 €", "No se puede saber con estos datos"]', 0),
    -- OCDE/INFE: riesgo y rentabilidad
    (5, '¿Verdadero o falso? Una inversión que promete mucha rentabilidad suele tener también mucho riesgo.', 'RR',
        '["Verdadero", "Falso"]', 0),
    -- OCDE/INFE: definición de inflación
    (6, '¿Verdadero o falso? Una inflación alta significa que el coste de la vida sube deprisa.', 'PF',
        '["Verdadero", "Falso"]', 0),
    -- OCDE/INFE: diversificación
    (7, '¿Verdadero o falso? Normalmente se puede reducir el riesgo de invertir en bolsa comprando acciones de muchas empresas distintas.', 'RR',
        '["Verdadero", "Falso"]', 0)
  ) AS p(orden, enunciado, area_pisa, opciones, opcion_correcta) ON TRUE
 WHERE c.codigo = 'CONOCIMIENTOS_ADULTOS';
