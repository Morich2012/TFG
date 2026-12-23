# Evaluación con familias: protocolo (BORRADOR)

> Borrador para que Miguel lo revise y reescriba. Las referencias marcadas con ⚠ hay que comprobarlas
> antes de citarlas en la memoria.

## Objetivo
Medir la **usabilidad percibida** de la app por adultos e hijos con el cuestionario SUS (System
Usability Scale, Brooke 1996) tras usarla en casa unos días, y recoger comentarios abiertos para las
conclusiones. No se mide el aprendizaje financiero a largo plazo (fuera del alcance del TFG); el
cuestionario de conocimientos de la app (bloque 3) da, como mucho, una foto antes/después orientativa.

## Participantes
- 3-5 familias con al menos un hijo de 6-14 años y un móvil Android (8.0 o superior) para él.
- Piloto previo con la familia de Miguel (29 dic-2 ene) para detectar fallos antes de las demás.
- **Consentimiento:** el adulto firma un consentimiento informado por él y por sus hijos; los hijos
  dan su asentimiento verbal. Pendiente de lo que diga el tutor sobre los menores.
- **Datos:** la app solo guarda del hijo nombre o apodo, avatar y año de nacimiento. Los cuestionarios
  SUS son anónimos (código de familia F1…F5, sin nombres). Al terminar se borran las familias del
  servidor (`borrar_familia`).

## Calendario (con la entrega del 11 ene)
| Fecha | Qué |
|---|---|
| hasta 26 dic | Reclutar familias; enviar hoja informativa y consentimiento |
| 27 dic | Servidor en marcha y APK firmado (`docs/despliegue.md`) |
| 27-29 dic | Sesión de arranque con cada familia (15 min, en persona o videollamada) |
| 27 dic-2 ene | Uso libre en casa (mínimo 4 días) |
| 2-4 ene | Cuestionarios SUS + 3 preguntas abiertas |
| 4-6 ene | Análisis (`analisis_sus.py`) y redacción de resultados |

## Sesión de arranque (tareas guiadas)
El adulto hace con el móvil delante, sin ayuda salvo que se atasque más de 2 minutos (anotar dónde):
1. Instalar el APK y crear la familia.
2. Dar de alta a un hijo y vincular su móvil con el código QR.
3. Crear dos tareas con recompensa y una recompensa en la tienda.
4. (Hijo) Marcar una tarea como hecha. (Adulto) Aprobarla.
5. (Hijo) Crear una hucha con meta y meter monedas.
6. (Adulto) Configurar la paga semanal con una parte de ahorro.

Anotar por tarea: completada sí/no, ayuda necesaria y comentarios espontáneos.

## Uso en casa
Sin guion: la familia usa la app como quiera. Sugerencia: 2-3 tareas al día, la paga del lunes y al
menos una compra en la tienda. Miguel puede mirar en el servidor si hay actividad (solo recuentos, sin
leer datos personales) para recordar a una familia que no la usa.

## Cuestionarios
- **Adulto:** SUS estándar (`cuestionario-sus.md`, versión de adultos) + preguntas abiertas.
- **Hijo:** SUS adaptado a niños (lenguaje sencillo y caras) + preguntas abiertas. Si el hijo tiene
  menos de 8 años, el adulto le lee las preguntas sin sugerir respuestas.
- Se pueden pasar en papel o en un formulario (Google Forms / Microsoft Forms) con las mismas
  preguntas y en el mismo orden; exportar a CSV con las columnas que espera `analisis_sus.py`.

## Análisis
`python analisis_sus.py respuestas.csv` calcula la puntuación SUS de cada cuestionario (0-100), la media,
la desviación típica y el intervalo de confianza del 95 % por grupo (adultos / hijos), y la sitúa en la
escala de adjetivos de Bangor et al. (2009). Referencia habitual: 68 es la media de muchos estudios
(Sauro y Lewis); por encima, usabilidad mejor que la media. Con 3-5 familias el intervalo será ancho:
hay que decirlo como limitación en la memoria.

## Referencias (comprobar)
- J. Brooke, "SUS: A 'quick and dirty' usability scale," in *Usability Evaluation in Industry*,
  Taylor & Francis, 1996.
- A. Bangor, P. Kortum y J. Miller, "Determining what individual SUS scores mean: Adding an adjective
  rating scale," *Journal of Usability Studies*, vol. 4, no. 3, 2009.
- J. Sauro y J. R. Lewis, *Quantifying the User Experience*, 2.ª ed., Morgan Kaufmann, 2016.
- ⚠ Versión española validada del SUS: buscar la de Sevilla-González et al. (JMIR Human Factors, 2020)
  y usar su redacción literal en lugar de la traducción de este borrador si está disponible.
- ⚠ SUS para niños: buscar una adaptación publicada (p. ej. trabajos de Putnam et al. sobre SUS con
  niños) para justificar la versión infantil; si no, presentarla como adaptación propia.
