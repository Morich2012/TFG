-- =============================================================================
-- V26 · Repaso del catálogo de vídeos y más tareas y premios ya hechos
--
-- Vídeos: tras probar la app con una familia, el catálogo se revisa con este
-- criterio: fuentes serias, en castellano de España y que expliquen bien el
-- concepto. Se retiran los de canales latinoamericanos o poco fiables (entre
-- ellos el del experimento de la golosina) y se añaden los de Finanzas para todos
-- (Banco de España y CNMV), Happy Learning, Smile and Learn, Economipedia,
-- Ecoduca, Finanzas para Mortales (Banco Santander), la OCU y RTVE.
--   * Un vídeo retirado no se borra: lo que ya vieron y acertaron los hijos (y su
--     experiencia y el logro «Mente curiosa») se conserva y una tarea de verlo
--     sigue funcionando; solo deja de salir en la lista de Aprende.
-- Catálogo comprobado el 30 dic 2026 con el oEmbed de YouTube (público e
-- incrustable). Las preguntas son del concepto, no de detalles del vídeo.
--
-- Plantillas: «Nueva tarea» y «Nuevo premio» abren una hoja con las ya hechas
-- por grupos; con 10 tareas y 6 premios se quedaba corta.
-- =============================================================================

ALTER TABLE video ADD COLUMN retirado_en TIMESTAMPTZ;

UPDATE video SET retirado_en = now()
 WHERE familia_id IS NULL AND youtube_id IN (
       'PSB_BOcJqgM', 'riIvp4Ze244', '0mLdi8icOZk', 'mkNpPSgdS6g', 'KwThc9K-I9U', 'GxXCnWObLY0',
       'Zqv6yfADo_c', '-4Wh6iUb91I', 'LR_8RY4RIGY', 'O5Ytyu-4umg', 'Qu0bMfzkAW0', 'l2UNLOyM2es',
       'm53xzKiudUw', 'PvViocJwYRI', 'USrqZyjeqlc', 'mScrR6dm-jk', 'zN-jBd_lL7M', 'ROwoPTIi4aU',
       'Ig2oPdzyG4g', 'tdV2OWBuMPQ', 'HjXyNxiTgLE', 'JzR_6psgLPM', 'TXXwBpcdyjE', 'qBJCQh1Z9II');

-- Los que se quedan llevaban un canal mal puesto: son de Finanzas para todos, hechos con Smile and Learn.
UPDATE video SET canal = 'Finanzas para todos (Banco de España y CNMV)'
 WHERE familia_id IS NULL AND youtube_id IN ('187yOH-TtDQ', 'TEKaSi2aijE', 'kHtnm2Urz_o');

INSERT INTO video (mecanica_codigo, youtube_id, titulo, canal, pregunta, respuesta_correcta, respuesta_mal_1, respuesta_mal_2) VALUES
    ('TAREAS', 'QrMfGiaG5iI', 'El trabajo y sus sectores', 'Happy Learning', '¿Qué recibe una persona a cambio de su trabajo?', 'Un sueldo', 'Nada', 'Solo un aplauso'),
    ('PAGA', 'nfS6x6lPahk', '¿Qué es el ahorro?', 'Ecoduca', 'Si cada semana guardas una parte de tu paga, estás…', 'Ahorrando', 'Gastando más', 'Pidiendo un préstamo'),
    ('MONEDERO', 'VzBJ_FV6eoI', 'La historia del dinero', 'Happy Learning', 'Antes de que existieran las monedas, la gente…', 'Cambiaba unas cosas por otras', 'Pagaba con tarjeta', 'No compraba nada'),
    ('TIENDA', 'vs2imuuY414', '¿Qué es el coste de oportunidad?', 'Ecoduca', 'El coste de oportunidad de una decisión es…', 'Lo mejor a lo que renuncias al elegir', 'El precio de lo que compras', 'Un descuento'),
    ('HUCHA_BLOQUEADA', 'xDArZr7RrRU', 'Una casa en el cerebro: aprender a controlarse', 'Smile and Learn', 'Cuando quieres algo ya pero te conviene esperar, ¿qué te ayuda?', 'Parar, respirar y pensar antes de actuar', 'Hacer lo primero que se me ocurra', 'Enfadarme'),
    ('PRESUPUESTO', 'W14ITBdgKx4', '¿Qué es un presupuesto?', 'Happy Learning', 'Un presupuesto compara…', 'Lo que vas a ingresar con lo que vas a gastar', 'Tus juguetes con los de tus amigos', 'Solo los precios de la tienda'),
    ('LISTA_DESEOS', 'yM0SeWPybu8', 'Consumo responsable: reducir, reutilizar y reciclar', 'Smile and Learn', 'Reducir significa…', 'Comprar y usar solo lo que necesito', 'Comprar más cosas', 'Tirar lo que no uso'),
    ('LISTA_DESEOS', 'mroALRHrNyk', 'Producción y consumo responsables', 'Smile and Learn', 'Consumir de forma responsable es…', 'Pensar si de verdad necesito algo antes de comprarlo', 'Comprar todo lo que anuncian', 'No comprar nunca nada'),
    ('COMPARAR_PRECIOS', 't3RPUz1ga7A', 'Compara y ahorra en tus compras', 'OCU', 'Para ahorrar en la compra conviene…', 'Comparar precios entre tiendas', 'Comprar siempre en la primera tienda', 'Mirar solo el envase'),
    ('OFERTA_DEMANDA', 'QdYya8wR3m4', 'La ley de la oferta y la demanda', 'Economipedia', 'Si mucha gente quiere algo y hay poco, el precio…', 'Sube', 'Baja', 'No cambia nunca'),
    ('OFERTA_DEMANDA', 'xn-FhaMnzmk', '¿Qué es la demanda?', 'Economipedia', 'La demanda es…', 'Lo que la gente quiere y puede comprar', 'Lo que fabrica una empresa', 'El dinero que guarda el banco'),
    ('TRANSFERENCIAS', 'NMcQatosBOo', '¿Qué formas de pago existen?', 'Ecoduca', 'Además de con monedas y billetes, se puede pagar…', 'Con tarjeta, con el móvil o con una transferencia', 'Solo con monedas', 'Con piedras'),
    ('TRANSFERENCIAS', '3Wb320njGAQ', 'El origen de los bancos', 'Happy Learning', 'Un banco sirve para…', 'Guardar el dinero y enviarlo de unas cuentas a otras', 'Comprar juguetes', 'Hacer los deberes'),
    ('INTERES_SIMPLE', 'xPg2-3Nh4J8', '¿Qué son los tipos de interés?', 'Economipedia', 'El tipo de interés es…', 'El porcentaje que se paga por prestar o guardar dinero', 'El precio de un juguete', 'Un tipo de moneda'),
    ('INTERES_COMPUESTO', '6YiZ5SIMBdY', 'Qué es el interés compuesto', 'Economipedia', 'Con el interés compuesto, los intereses…', 'Se suman y también ganan intereses', 'Desaparecen', 'Son siempre los mismos'),
    ('INFLACION', '7o-Fjt1kJ_U', '¿Qué es la inflación?', 'Economipedia', 'La inflación es…', 'Que los precios suben con el tiempo', 'Que los precios bajan siempre', 'Un tipo de hucha'),
    ('INFLACION', 'ds92E1wTCLE', '¿Qué son la inflación y la deflación?', 'Ecoduca', 'Si los precios bajan en general, eso se llama…', 'Deflación', 'Inflación', 'Interés'),
    ('ADELANTO_PAGA', '32yrrwGvTaw', '¿Me conviene pedir un préstamo?', 'Finanzas para Mortales (Banco Santander)', 'Antes de pedir prestado conviene mirar…', 'Cuánto devolverás en total y cuándo', 'Nada: pedir prestado es gratis', 'Solo el color del billete'),
    ('PRESTAMOS', '9LHWdTZjlmw', '¿Qué es un préstamo?', 'Ecoduca', 'En un préstamo, quien recibe el dinero…', 'Se compromete a devolverlo, a veces con intereses', 'Se lo queda para siempre', 'Tiene que regalarlo'),
    ('ESTADO_FAMILIAR', 'v2bNm-UahF4', '¿Qué son los impuestos y el dinero público?', 'Happy Learning', 'Los impuestos sirven para pagar…', 'Cosas de todos, como colegios, parques y hospitales', 'Los juguetes de cada uno', 'Nada'),
    ('ESTADO_FAMILIAR', 'c71Ptm9IUmI', '¿Qué son los impuestos?', 'Ecoduca', 'Los impuestos los pagan…', 'Las personas y las empresas, según lo que ganan o gastan', 'Solo los niños', 'Nadie'),
    ('SERVICIOS', 'vSA1oq_kLWs', '¿Qué es una empresa?', 'Happy Learning', 'Una empresa…', 'Ofrece productos o servicios a cambio de dinero', 'Regala todo lo que hace', 'Solo existe en los cuentos'),
    ('SUSCRIPCIONES', 'GZUWNqEgY6A', 'Reducir los gastos hormiga, clave para el ahorro', 'RTVE Noticias', 'Un gasto hormiga es…', 'Un gasto pequeño que, repetido, suma mucho', 'Un gasto en hormigas', 'Un gasto muy grande de una vez');

INSERT INTO plantilla_tarea (titulo, grupo, recompensa_sugerida, icono) VALUES
    ('Ordenar los juguetes',                   'recoger',  5,  'caja'),
    ('Preparar la mochila del cole',           'recoger',  5,  'mochila'),
    ('Fregar los platos',                      'cocina',   10, 'platos'),
    ('Preparar el desayuno',                   'cocina',   10, 'sarten'),
    ('Barrer o fregar el suelo',               'limpieza', 15, 'cubo'),
    ('Ayudar a llevar la compra',              'recados',  5,  'compra'),
    ('Regar las plantas',                      'jardin',   5,  'planta'),
    ('Hacer los deberes sin que te lo digan',  'estudio',  10, 'libro'),
    ('Leer 20 minutos',                        'estudio',  10, 'libro'),
    ('Doblar y guardar la ropa',               'ropa',     10, 'ropa'),
    ('Tender la ropa',                         'ropa',     10, 'ropa'),
    ('Dar de comer a la mascota',              'mascotas', 5,  'mascota'),
    ('Pasear al perro',                        'mascotas', 10, 'mascota');

INSERT INTO plantilla_recompensa (nombre, tipo, precio_sugerido, icono, categoria_id, precio_euros)
SELECT v.nombre, v.tipo, v.precio, v.icono, c.id, v.euros
  FROM (VALUES
        ('Bolsa de chuches',                    'REGALO',      15,  'chuches',   'CAPRICHOS',   NULL::NUMERIC),
        ('Libro nuevo',                         'REGALO',      80,  'libro',     'JUGUETES',    NULL),
        ('Camiseta',                            'REGALO',      150, 'ropa',      'ROPA',        NULL),
        ('Canción o juego para el móvil',       'REGALO',      50,  'musica',    'TECNOLOGIA',  NULL),
        ('Regalo para alguien de la familia',   'REGALO',      60,  'regalo',    'REGALOS',     NULL),
        ('Elegir la película del sábado',       'ACTIVIDAD',   25,  'pantalla',  'OCIO',        NULL),
        ('Invitar a un amigo a casa',           'ACTIVIDAD',   40,  'juguete',   'OCIO',        NULL),
        ('Excursión en bici con la familia',    'ACTIVIDAD',   60,  'excursion', 'OCIO',        NULL),
        ('Entrada al parque de atracciones',    'ACTIVIDAD',   300, 'entrada',   'OCIO',        NULL),
        ('10 € en mano',                        'DINERO_REAL', 100, 'euro',      'DINERO_REAL', 10.00))
       AS v(nombre, tipo, precio, icono, codigo, euros)
  JOIN categoria c ON c.codigo = v.codigo;
