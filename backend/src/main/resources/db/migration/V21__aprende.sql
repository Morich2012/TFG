-- =============================================================================
-- V21 · Aprende (RF-29 a RF-33, RF-45, RF-49 a RF-51)
--
-- Vídeos cortos sobre cada concepto, con una pregunta para comprobar que se ha
-- entendido:
--   * video: el catálogo de la app (familia_id NULL, cargado aquí) y los que añade
--     cada familia. Solo se guarda el identificador de YouTube; la app los abre con
--     youtube-nocookie (sin cookies de seguimiento) dentro de la propia app.
--     La pregunta es opcional en los de la familia: sin ella, basta con verlo.
--   * video_oculto: un adulto quita un vídeo del catálogo para su familia.
--   * video_recomendado: un adulto recomienda un vídeo a un hijo (lo ve aunque aún
--     no tenga la mecánica desbloqueada).
--   * visualizacion: lo que ha visto y acertado cada miembro. El primer acierto
--     de cada vídeo da experiencia; cinco, el logro «Mente curiosa».
--   * tarea.video_id: tarea de ver un vídeo. Se entrega sola al acertar su
--     pregunta (o al verlo, si no tiene) y el adulto la aprueba como cualquier otra.
-- Catálogo comprobado el 26 dic 2026 con el oEmbed de YouTube (público e
-- incrustable). Las preguntas son del concepto, no de detalles del vídeo.
-- =============================================================================

CREATE TABLE video (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id          BIGINT       REFERENCES familia(id) ON DELETE CASCADE,
    mecanica_codigo     VARCHAR(30)  NOT NULL REFERENCES mecanica(codigo),
    youtube_id          VARCHAR(11)  NOT NULL CHECK (youtube_id ~ '^[A-Za-z0-9_-]{11}$'),
    titulo              VARCHAR(120) NOT NULL,
    canal               VARCHAR(80),
    pregunta            VARCHAR(200),
    respuesta_correcta  VARCHAR(100),
    respuesta_mal_1     VARCHAR(100),
    respuesta_mal_2     VARCHAR(100),
    creado_por          BIGINT       REFERENCES miembro(id) ON DELETE SET NULL,
    creado_en           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT video_pregunta_completa CHECK (
        (pregunta IS NULL) = (respuesta_correcta IS NULL) AND (pregunta IS NULL) = (respuesta_mal_1 IS NULL)
        AND (pregunta IS NULL) = (respuesta_mal_2 IS NULL)),
    CONSTRAINT video_uno_por_familia UNIQUE NULLS NOT DISTINCT (familia_id, youtube_id)
);
CREATE INDEX video_familia_idx ON video(familia_id);

CREATE TABLE video_oculto (
    familia_id      BIGINT       NOT NULL REFERENCES familia(id) ON DELETE CASCADE,
    video_id        BIGINT       NOT NULL REFERENCES video(id) ON DELETE CASCADE,
    ocultado_en     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    PRIMARY KEY (familia_id, video_id)
);

CREATE TABLE video_recomendado (
    familia_id      BIGINT       NOT NULL,
    video_id        BIGINT       NOT NULL REFERENCES video(id) ON DELETE CASCADE,
    hijo_id         BIGINT       NOT NULL,
    recomendado_por BIGINT       REFERENCES miembro(id) ON DELETE SET NULL,
    recomendado_en  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    PRIMARY KEY (video_id, hijo_id),
    CONSTRAINT video_recomendado_hijo_fk FOREIGN KEY (familia_id, hijo_id)
        REFERENCES miembro(familia_id, id) ON DELETE CASCADE
);

CREATE TABLE visualizacion (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    familia_id      BIGINT       NOT NULL,
    video_id        BIGINT       NOT NULL REFERENCES video(id) ON DELETE CASCADE,
    miembro_id      BIGINT       NOT NULL,
    vista_en        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    intentos        INTEGER      NOT NULL DEFAULT 0 CHECK (intentos >= 0),
    acertada_en     TIMESTAMPTZ,
    CONSTRAINT visualizacion_una UNIQUE (video_id, miembro_id),
    CONSTRAINT visualizacion_miembro_fk FOREIGN KEY (familia_id, miembro_id)
        REFERENCES miembro(familia_id, id) ON DELETE CASCADE
);
CREATE INDEX visualizacion_familia_idx ON visualizacion(familia_id);

ALTER TABLE tarea ADD COLUMN video_id BIGINT REFERENCES video(id) ON DELETE SET NULL;

INSERT INTO logro (codigo, nombre, descripcion, concepto, area_pisa, puntos, icono) VALUES
    ('MENTE_CURIOSA', 'Mente curiosa', 'Acierta la pregunta de cinco vídeos de Aprende', 'Aprender sobre el dinero', 'DT', 30, 'bombilla');

INSERT INTO video (mecanica_codigo, youtube_id, titulo, canal, pregunta, respuesta_correcta, respuesta_mal_1, respuesta_mal_2) VALUES
    ('TAREAS', '8WS0JyhJ5Gc', '¿Para qué sirve el trabajo?', 'Aprendemos juntos KIDS (BBVA)', '¿Para qué trabajan los mayores?', 'Para ganar dinero y pagar lo que necesitan', 'Porque el dinero crece en los árboles', 'Solo para no aburrirse'),
    ('TAREAS', 'PSB_BOcJqgM', 'Ahorrando Ando: ¿qué es el dinero?', 'Once Niñas y Niños', '¿Para qué sirve el dinero?', 'Para cambiarlo por cosas que necesitamos o queremos', 'Solo para coleccionarlo', 'Para nada'),
    ('PAGA', 'riIvp4Ze244', 'Aprende sobre el dinero', 'ENEN Para niños', 'Cuando te llega dinero, ¿qué es buena idea?', 'Guardar una parte y gastar el resto con cabeza', 'Gastarlo todo el mismo día', 'Esconderlo y olvidarlo'),
    ('MONEDERO', '0mLdi8icOZk', 'Finanzas para niños: ¿qué es el dinero?', 'Hábitos Financieros con Paola Garzón', '¿Por qué conviene saber cuánto dinero tienes?', 'Para decidir bien en qué gastarlo', 'Mejor no mirarlo nunca', 'Para gastarlo más rápido'),
    ('TIENDA', '-Gr915BFG28', '¿Qué es el coste de oportunidad?', 'Economía Desde Casa', 'Si eliges ir al cine en vez de comprar un libro, el coste de oportunidad es…', 'El libro que dejas de comprar', 'La entrada del cine', 'Nada, no cuesta nada'),
    ('TIENDA', 'mkNpPSgdS6g', 'El coste de oportunidad, fácil', 'Better Wallet en Español', '¿Qué es el coste de oportunidad?', 'Lo mejor a lo que renuncias al elegir otra cosa', 'El precio de la etiqueta', 'Una oferta de la tienda'),
    ('HUCHA_META', '187yOH-TtDQ', '¿Qué es el ahorro?', 'Smile and Learn', '¿Qué es ahorrar?', 'Guardar una parte del dinero para usarla después', 'Gastarlo todo enseguida', 'Pedir dinero prestado'),
    ('HUCHA_META', 'BEipfFEVzVU', 'El ahorro explicado para niños y niñas', 'Finanzas para todos (Banco de España y CNMV)', '¿Por qué es bueno ahorrar?', 'Para conseguir cosas que cuestan más y tener para imprevistos', 'Porque el dinero guardado desaparece', 'No es bueno ahorrar'),
    ('HUCHA_META', 'KwThc9K-I9U', 'Ahorrando Ando: ¿qué es el ahorro?', 'Once Niñas y Niños', '¿Qué ayuda a ahorrar para algo que quieres?', 'Tener una meta y guardar un poco cada vez', 'Comprar todo lo que veo', 'Esperar a que el dinero aparezca solo'),
    ('HUCHA_SOLIDARIA', 'GxXCnWObLY0', '¿Qué es la solidaridad?', 'Conceptos Básicos', 'Ser solidario es…', 'Ayudar a quien lo necesita', 'Quedarse todo para uno', 'Ganar siempre a los demás'),
    ('HUCHA_SOLIDARIA', 'o1FcvkBiCQk', 'Bajo una seta: un cuento sobre la solidaridad', 'AMEI-WAECE', '¿Qué pasa cuando compartimos y ayudamos?', 'Que todos estamos mejor', 'Que nos quedamos sin nada', 'Que nadie se da cuenta'),
    ('HUCHA_BLOQUEADA', 'Zqv6yfADo_c', 'El experimento de la golosina', 'Stefanie Cuevas Belmares', 'En el experimento, ¿qué conseguían los niños que esperaban?', 'Una golosina más', 'Nada', 'Un castigo'),
    ('PRESUPUESTO', 'TEKaSi2aijE', '¿Qué es un presupuesto?', 'Smile and Learn', 'Un presupuesto sirve para…', 'Planear antes en qué vas a gastar el dinero', 'Gastar sin mirar', 'Ganar dinero sin trabajar'),
    ('PRESUPUESTO', '-4Wh6iUb91I', 'Ahorrando Ando: ¿qué es un presupuesto?', 'Once Niñas y Niños', 'En un presupuesto apuntas…', 'Lo que te entra y lo que vas a gastar', 'Solo lo que quieres comprar', 'Los nombres de tus amigos'),
    ('PRESUPUESTO', 'kHtnm2Urz_o', 'Ahorro y presupuesto para niños', 'Smile and Learn', 'Antes de gastar, conviene…', 'Pensar si de verdad lo necesito', 'Comprar rápido antes de que se acabe', 'Pedir más dinero'),
    ('LISTA_DESEOS', 'LR_8RY4RIGY', 'Ahorrando Ando: ¿qué es el consumo responsable?', 'Once Niñas y Niños', 'Consumir de forma responsable es…', 'Pensar si de verdad necesito algo antes de comprarlo', 'Comprar todo lo que anuncian', 'No comprar nunca nada'),
    ('LISTA_DESEOS', 'O5Ytyu-4umg', 'Cómo resistir los trucos de venta', 'Learn with Socrates', 'Un anuncio dice «¡Solo hoy!». ¿Qué haces?', 'Pensarlo con calma: puede ser un truco para que compres rápido', 'Comprarlo ya, sin pensar', 'Comprar dos por si acaso'),
    ('COMPARAR_PRECIOS', 'Qu0bMfzkAW0', '¿Qué paquete conviene más?', 'Wonder in Practice', 'Para saber qué paquete conviene más, comparas…', 'El precio por unidad', 'El tamaño de la caja', 'El color del envase'),
    ('COMPARAR_PRECIOS', 'l2UNLOyM2es', 'Comparar precios por unidad', 'Cooking Matters', 'El precio por unidad se calcula…', 'Dividiendo el precio entre las unidades', 'Sumando el precio y las unidades', 'Mirando solo el precio grande'),
    ('OFERTA_DEMANDA', 'm53xzKiudUw', 'Oferta y demanda', 'educarchile', 'Si mucha gente quiere algo y hay poco, el precio…', 'Sube', 'Baja', 'No cambia nunca'),
    ('OFERTA_DEMANDA', 'PvViocJwYRI', 'Oferta y demanda para principiantes', 'Kotaro en Español', 'Si en verano sobra mucha ropa de invierno, su precio…', 'Baja', 'Sube', 'Se duplica'),
    ('TRANSFERENCIAS', 'USrqZyjeqlc', 'Diferentes formas de pagar', 'Learn with Socrates', 'Además de con monedas y billetes, se puede pagar…', 'Con tarjeta o con una transferencia', 'Solo con monedas', 'Con piedras'),
    ('INTERES_COMPUESTO', 'mScrR6dm-jk', 'Interés compuesto para niños', 'Marc Lagrange', 'Con el interés compuesto, el premio de cada vez…', 'Se suma y también gana premio', 'Desaparece', 'Es siempre el mismo'),
    ('INFLACION', 'zN-jBd_lL7M', 'La inflación explicada con caramelos', 'La Educana', 'Con inflación, con la misma moneda compras…', 'Menos caramelos que antes', 'Más caramelos que antes', 'Siempre los mismos'),
    ('INFLACION', 'ROwoPTIi4aU', 'Un cuento sobre la inflación', 'Bolsas e Inversión', 'La inflación es…', 'Que los precios suben con el tiempo', 'Que los precios bajan siempre', 'Un tipo de hucha'),
    ('ADELANTO_PAGA', 'Ig2oPdzyG4g', '¿Qué es una deuda y qué es un préstamo?', 'Hivos América Latina', 'Antes de pedir prestado conviene mirar…', 'Cuánto devolverás y cuándo', 'Nada: pedir prestado es gratis', 'Solo el color del billete'),
    ('PRESTAMOS', 'tdV2OWBuMPQ', 'El préstamo explicado para niños', 'Derecho explicado para niños', 'En un préstamo, quien recibe el dinero…', 'Se compromete a devolverlo', 'Se lo queda para siempre', 'Tiene que regalarlo'),
    ('ESTADO_FAMILIAR', 'HjXyNxiTgLE', '¿Qué son los impuestos?', 'TuPymeContable', 'Los impuestos sirven para pagar…', 'Cosas de todos, como colegios, parques y hospitales', 'Los juguetes de cada uno', 'Nada'),
    ('ESTADO_FAMILIAR', 'JzR_6psgLPM', 'El IVA para niños', 'Learn with Socrates', 'El IVA es un impuesto que se paga…', 'Al comprar cosas', 'Al dormir', 'Solo los domingos'),
    ('SERVICIOS', 'TXXwBpcdyjE', 'Emprender para niños y jóvenes', 'Aprendiverso', 'Emprender es…', 'Poner en marcha una idea que les sirve a otros', 'Esperar a que otros lo hagan', 'Copiar los deberes'),
    ('SUSCRIPCIONES', 'qBJCQh1Z9II', '¿Qué son los gastos hormiga?', 'UTalcaTV', 'Un gasto hormiga es…', 'Un gasto pequeño que, repetido, suma mucho', 'Un gasto en hormigas', 'Un gasto muy grande de una vez');
